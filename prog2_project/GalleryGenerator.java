import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

public class GalleryGenerator {

    private final File rootDir;
    private final Set<String> imageExtensions = Set.of(
            ".jpg", ".jpeg", ".png", ".gif", ".bmp", ".webp"
    );

    public GalleryGenerator(File rootDir) {
        this.rootDir = rootDir;
    }

    public static void main(String[] args) {
        // 1. Validate argument count (1 for generate, 2 for clean)
        if (args.length < 1) {
            System.err.println("Error: Too few arguments. Please provide the root directory path.");
            System.err.println("Usage: java GalleryGenerator <root_directory> [--clean]");
            System.exit(1);
        }
        if (args.length > 2) {
            System.err.println("Error: Too many arguments.");
            System.err.println("Usage: java GalleryGenerator <root_directory> [--clean]");
            System.exit(1);
        }

        boolean cleanMode = false;
        if (args.length == 2) {
            if (args[1].equalsIgnoreCase("--clean")) {
                cleanMode = true;
            } else {
                System.err.println("Error: Unknown option '" + args[1] + "'. Use --clean to remove HTML files.");
                System.exit(1);
            }
        }

        // 2. Validate that the path is an existing directory
        File rootDir = new File(args[0]);
        if (!rootDir.exists() || !rootDir.isDirectory()) {
            System.err.println("Error: The provided path is not a valid directory: " + args[0]);
            System.exit(1);
        }

        // 3. Create an instance and call non-static methods
        GalleryGenerator generator = new GalleryGenerator(rootDir);
        try {
            if (cleanMode) {
                int deletedCount = generator.clean();
                System.out.println("Cleanup complete. Removed " + deletedCount + " HTML file(s).");
            } else {
                generator.generate();
                System.out.println("Gallery successfully generated starting at: " + rootDir.getAbsolutePath());
            }
        } catch (IOException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        }
    }

    /**
     * Starts recursive HTML gallery generation from the root directory.
     */
    public void generate() throws IOException {
        processDirectory(this.rootDir, 0);
    }

    /**
     * Starts recursive removal of all .html files from the root directory.
     */
    public int clean() throws IOException {
        return cleanHtmlFiles(this.rootDir);
    }

    /**
     * Recursively processes a directory, generating its index.html and
     * an individual HTML page for each image inside it.
     */
    private void processDirectory(File dir, int depth) throws IOException {
        File[] entries = dir.listFiles();
        if (entries == null) {
            return;
        }

        Arrays.sort(entries, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));

        List<File> validSubDirs = new ArrayList<>();
        List<File> images = new ArrayList<>();

        for (File entry : entries) {
            if (entry.isDirectory()) {
                if (hasImages(entry)) {
                    validSubDirs.add(entry);
                }
            } else if (entry.isFile() && isImageFile(entry)) {
                images.add(entry);
            }
        }

        generateIndexHtml(dir, validSubDirs, images, depth);

        for (int i = 0; i < images.size(); i++) {
            generateImageHtml(dir, images, i, depth);
        }

        for (File subDir : validSubDirs) {
            processDirectory(subDir, depth + 1);
        }
    }

    /**
     * Recursively deletes all .html files inside the given directory and its subdirectories.
     */
    private int cleanHtmlFiles(File dir) throws IOException {
        File[] entries = dir.listFiles();
        if (entries == null) {
            return 0;
        }

        int deletedCount = 0;
        for (File entry : entries) {
            if (entry.isDirectory()) {
                deletedCount += cleanHtmlFiles(entry);
            } else if (entry.isFile() && entry.getName().toLowerCase().endsWith(".html")) {
                Files.delete(entry.toPath());
                deletedCount++;
            }
        }
        return deletedCount;
    }

    /**
     * Recursively checks if a directory contains at least one image file.
     */
    private boolean hasImages(File dir) {
        File[] entries = dir.listFiles();
        if (entries == null) {
            return false;
        }

        for (File entry : entries) {
            if (entry.isFile() && isImageFile(entry)) {
                return true;
            }
            if (entry.isDirectory() && hasImages(entry)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks whether a file has a supported image extension.
     */
    private boolean isImageFile(File file) {
        String name = file.getName().toLowerCase();
        int dotIndex = name.lastIndexOf('.');
        if (dotIndex == -1) {
            return false;
        }
        String ext = name.substring(dotIndex);
        return imageExtensions.contains(ext);
    }

    /**
     * Generates index.html for a directory, listing subdirectories and images.
     */
    private void generateIndexHtml(File dir, List<File> subDirs, List<File> images, int depth) throws IOException {
        String rootPath = getRootIndexPath(depth);
        StringBuilder html = new StringBuilder();

        html.append("<!DOCTYPE html>\n");
        html.append("<html lang=\"en\">\n<head>\n");
        html.append("  <meta charset=\"UTF-8\">\n");
        html.append("  <title>Gallery - ").append(escapeHtml(dir.getName())).append("</title>\n");
        html.append(getStyles());
        html.append("</head>\n<body>\n");

        // Start Page section
        html.append("  <header>\n");
        html.append("    <h1><a href=\"").append(rootPath).append("\">Start Page</a></h1>\n");
        html.append("  </header>\n");
        html.append("  <hr>\n");

        // Directories section
        html.append("  <section>\n");
        html.append("    <h2>Directories:</h2>\n");
        html.append("    <ul>\n");
        if (depth > 0) {
            html.append("      <li><a href=\"../index.html\">&lt;&lt; (Parent Directory)</a></li>\n");
        }
        for (File subDir : subDirs) {
            String name = subDir.getName();
            html.append("      <li><a href=\"").append(escapeHtml(name)).append("/index.html\">")
                .append(escapeHtml(name)).append("</a></li>\n");
        }
        html.append("    </ul>\n");
        html.append("  </section>\n");
        html.append("  <hr>\n");

        // Images section
        html.append("  <section>\n");
        html.append("    <h2>Images:</h2>\n");
        if (images.isEmpty()) {
            html.append("    <p>No images directly in this folder.</p>\n");
        } else {
            html.append("    <ul>\n");
            for (File img : images) {
                String htmlName = getHtmlFileName(img);
                html.append("      <li><a href=\"").append(escapeHtml(htmlName)).append("\">")
                    .append(escapeHtml(img.getName())).append("</a></li>\n");
            }
            html.append("    </ul>\n");
        }
        html.append("  </section>\n");

        html.append("</body>\n</html>\n");

        Path outputPath = dir.toPath().resolve("index.html");
        Files.writeString(outputPath, html.toString(), StandardCharsets.UTF_8);
    }

    /**
     * Generates an individual HTML page for a single image with navigation controls.
     */
    private void generateImageHtml(File dir, List<File> images, int index, int depth) throws IOException {
        File currentImage = images.get(index);
        String rootPath = getRootIndexPath(depth);
        boolean isFirst = (index == 0);
        boolean isLast = (index == images.size() - 1);

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>\n");
        html.append("<html lang=\"en\">\n<head>\n");
        html.append("  <meta charset=\"UTF-8\">\n");
        html.append("  <title>").append(escapeHtml(currentImage.getName())).append("</title>\n");
        html.append(getStyles());
        html.append("</head>\n<body>\n");

        // Start Page link
        html.append("  <header>\n");
        html.append("    <h1><a href=\"").append(rootPath).append("\">Start Page</a></h1>\n");
        html.append("  </header>\n");
        html.append("  <hr>\n");

        // Up arrow to parent directory's index.html
        html.append("  <div class=\"nav\">\n");
        html.append("    <a href=\"index.html\" title=\"Back to directory\">&#8593; Up</a>\n");
        html.append("  </div>\n");

        // Prev / Filename / Next navigation
        html.append("  <div class=\"nav\">\n");

        if (isFirst) {
            html.append("    <span class=\"disabled\">&lt;&lt;</span>\n");
        } else {
            String prevHtml = getHtmlFileName(images.get(index - 1));
            html.append("    <a href=\"").append(escapeHtml(prevHtml)).append("\">&lt;&lt;</a>\n");
        }

        html.append("    <strong class=\"filename\">").append(escapeHtml(currentImage.getName())).append("</strong>\n");

        if (isLast) {
            html.append("    <span class=\"disabled\">&gt;&gt;</span>\n");
        } else {
            String nextHtml = getHtmlFileName(images.get(index + 1));
            html.append("    <a href=\"").append(escapeHtml(nextHtml)).append("\">&gt;&gt;</a>\n");
        }

        html.append("  </div>\n");

        // Image display (clickable to go to next image, except for the last image)
        html.append("  <div class=\"image-container\">\n");
        String imgTag = "<img src=\"" + escapeHtml(currentImage.getName()) + "\" alt=\""
                + escapeHtml(currentImage.getName()) + "\">";

        if (isLast) {
            html.append("    ").append(imgTag).append("\n");
        } else {
            String nextHtml = getHtmlFileName(images.get(index + 1));
            html.append("    <a href=\"").append(escapeHtml(nextHtml)).append("\">").append(imgTag).append("</a>\n");
        }
        html.append("  </div>\n");

        html.append("</body>\n</html>\n");

        Path outputPath = dir.toPath().resolve(getHtmlFileName(currentImage));
        Files.writeString(outputPath, html.toString(), StandardCharsets.UTF_8);
    }

    private String getHtmlFileName(File imageFile) {
        String name = imageFile.getName();
        int dotIndex = name.lastIndexOf('.');
        if (dotIndex == -1) {
            return name + ".html";
        }
        return name.substring(0, dotIndex) + ".html";
    }

    private String getRootIndexPath(int depth) {
        return "../".repeat(depth) + "index.html";
    }

    private String escapeHtml(String text) {
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;");
    }

    private String getStyles() {
        return """
                  <style>
                    body { font-family: Arial, sans-serif; margin: 20px; }
                    a { text-decoration: none; color: #0066cc; }
                    a:hover { text-decoration: underline; }
                    .nav { margin: 12px 0; font-size: 1.2em; }
                    .filename { margin: 0 15px; }
                    .disabled { color: #aaa; cursor: default; }
                    .image-container { margin-top: 15px; }
                    .image-container img { max-width: 80vw; max-height: 75vh; border: 1px solid #ccc; }
                  </style>
                """;
    }
}