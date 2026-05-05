package com.imageprocessing;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import java.util.Queue;
import java.util.LinkedList;

public class MomentsThreshold {
    private BufferedImage image;
    private int width;
    private int height;

    public MomentsThreshold(String imagePath) throws IOException {
        this.image = ImageIO.read(new File(imagePath));
        this.width = image.getWidth();
        this.height = image.getHeight();
    }

    private int computeGrayValue(int rgb) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        return (r + g + b) / 3;
    }

    private boolean[][] buildForegroundMask() {
        int[] background = estimateBackgroundColor();
        boolean[][] mask = new boolean[height][width];

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                mask[y][x] = isForegroundPixel(image.getRGB(x, y), background);
            }
        }

        return mask;
    }

    private int[] estimateBackgroundColor() {
        long sumR = 0;
        long sumG = 0;
        long sumB = 0;
        int count = 0;

        for (int x = 0; x < width; x++) {
            int topRgb = image.getRGB(x, 0);
            int bottomRgb = image.getRGB(x, height - 1);
            sumR += (topRgb >> 16) & 0xFF;
            sumG += (topRgb >> 8) & 0xFF;
            sumB += topRgb & 0xFF;
            sumR += (bottomRgb >> 16) & 0xFF;
            sumG += (bottomRgb >> 8) & 0xFF;
            sumB += bottomRgb & 0xFF;
            count += 2;
        }

        for (int y = 1; y < height - 1; y++) {
            int leftRgb = image.getRGB(0, y);
            int rightRgb = image.getRGB(width - 1, y);
            sumR += (leftRgb >> 16) & 0xFF;
            sumG += (leftRgb >> 8) & 0xFF;
            sumB += leftRgb & 0xFF;
            sumR += (rightRgb >> 16) & 0xFF;
            sumG += (rightRgb >> 8) & 0xFF;
            sumB += rightRgb & 0xFF;
            count += 2;
        }

        return new int[] {
            (int) (sumR / count),
            (int) (sumG / count),
            (int) (sumB / count)
        };
    }

    private boolean isForegroundPixel(int rgb, int[] background) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int gray = (r + g + b) / 3;

        int dr = r - background[0];
        int dg = g - background[1];
        int db = b - background[2];
        int distanceSquared = dr * dr + dg * dg + db * db;

        return distanceSquared > 45 * 45 && (gray < 140 || gray > 190);
    }

    public BufferedImage binarizeImage() {
        BufferedImage colorImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        boolean[][] binaryMap = buildForegroundMask();

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                colorImage.setRGB(x, y, binaryMap[y][x] ? 0xFF0000 : 0xFFFF00);
            }
        }
        return colorImage;
    }

    public BufferedImage detectContours() {
        BufferedImage contourImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                contourImage.setRGB(x, y, 0xFFFFFF);
            }
        }

        boolean[][] binaryMap = buildForegroundMask();
        binaryMap = erode(binaryMap, 1);
        binaryMap = dilate(binaryMap, 1);

        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                if (binaryMap[y][x]) {
                    boolean isBoundary = false;
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dx = -1; dx <= 1; dx++) {
                            if ((dx != 0 || dy != 0) && !binaryMap[y + dy][x + dx]) {
                                isBoundary = true;
                                break;
                            }
                        }
                        if (isBoundary) break;
                    }
                    if (isBoundary) {
                        contourImage.setRGB(x, y, 0xFF0000);
                    }
                }
            }
        }
        return contourImage;
    }

    public BufferedImage performSegmentation() {
        BufferedImage segmentationImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                segmentationImage.setRGB(x, y, image.getRGB(x, y));
            }
        }

        boolean[][] binaryMap = buildForegroundMask();
        binaryMap = erode(binaryMap, 1);
        binaryMap = dilate(binaryMap, 5);
        binaryMap = removeSmallComponents(binaryMap, 150);

        int[][] labelMap = new int[height][width];
        boolean[][] visited = new boolean[height][width];
        int numLabels = 0;

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (binaryMap[y][x] && !visited[y][x]) {
                    numLabels++;
                    bfsLabel(binaryMap, visited, labelMap, x, y, numLabels);
                }
            }
        }

        long[] sumX = new long[numLabels + 1];
        long[] sumY = new long[numLabels + 1];
        int[] counts = new int[numLabels + 1];

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int label = labelMap[y][x];
                if (label > 0) {
                    sumX[label] += x;
                    sumY[label] += y;
                    counts[label]++;
                }
            }
        }

        int[] labelGroup = new int[numLabels + 1];
        boolean[] groupUsed = new boolean[3];
        for (int label = 1; label <= numLabels; label++) {
            if (counts[label] > 0) {
                double centroidX = (double) sumX[label] / counts[label];
                int group = (int) (centroidX * 3.0 / width);
                if (group < 0) {
                    group = 0;
                }
                if (group > 2) {
                    group = 2;
                }
                labelGroup[label] = group;
                groupUsed[group] = true;
            }
        }

        int detectedObjects = 0;
        for (boolean used : groupUsed) {
            if (used) {
                detectedObjects++;
            }
        }

        System.out.println("Detected " + detectedObjects + " objects");

        int segmentationColor = 0xFF0000;

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int label = labelMap[y][x];
                if (label > 0) {
                    int blended = blendColor(segmentationImage.getRGB(x, y), segmentationColor, 0.5f);
                    segmentationImage.setRGB(x, y, blended);
                }
            }
        }

        return segmentationImage;
    }

    private boolean[][] removeSmallComponents(boolean[][] input, int minSize) {
        int h = input.length;
        int w = input[0].length;
        boolean[][] visited = new boolean[h][w];
        boolean[][] output = new boolean[h][w];

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                output[y][x] = input[y][x];
            }
        }

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (output[y][x] && !visited[y][x]) {
                    java.util.ArrayList<int[]> component = new java.util.ArrayList<>();
                    Queue<int[]> queue = new LinkedList<>();
                    queue.offer(new int[]{x, y});
                    visited[y][x] = true;

                    while (!queue.isEmpty()) {
                        int[] pos = queue.poll();
                        int px = pos[0];
                        int py = pos[1];
                        component.add(pos);

                        int[] dx = {-1, 1, 0, 0};
                        int[] dy = {0, 0, -1, 1};
                        for (int i = 0; i < 4; i++) {
                            int nx = px + dx[i];
                            int ny = py + dy[i];
                            if (nx >= 0 && nx < w && ny >= 0 && ny < h && output[ny][nx] && !visited[ny][nx]) {
                                visited[ny][nx] = true;
                                queue.offer(new int[]{nx, ny});
                            }
                        }
                    }

                    if (component.size() < minSize) {
                        for (int[] pos : component) {
                            output[pos[1]][pos[0]] = false;
                        }
                    }
                }
            }
        }

        return output;
    }

    private int blendColor(int baseColor, int overlayColor, float alpha) {
        int baseR = (baseColor >> 16) & 0xFF;
        int baseG = (baseColor >> 8) & 0xFF;
        int baseB = baseColor & 0xFF;
        int overlayR = (overlayColor >> 16) & 0xFF;
        int overlayG = (overlayColor >> 8) & 0xFF;
        int overlayB = overlayColor & 0xFF;
        
        int r = (int) (baseR * (1 - alpha) + overlayR * alpha);
        int g = (int) (baseG * (1 - alpha) + overlayG * alpha);
        int b = (int) (baseB * (1 - alpha) + overlayB * alpha);
        
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private void bfsLabel(boolean[][] grid, boolean[][] visited, int[][] labelMap, 
                          int sx, int sy, int label) {
        Queue<int[]> queue = new LinkedList<>();
        queue.offer(new int[]{sx, sy});
        visited[sy][sx] = true;
        labelMap[sy][sx] = label;

        int[] dx = {-1, 1, 0, 0};
        int[] dy = {0, 0, -1, 1};

        while (!queue.isEmpty()) {
            int[] pos = queue.poll();
            int x = pos[0];
            int y = pos[1];

            for (int i = 0; i < 4; i++) {
                int nx = x + dx[i];
                int ny = y + dy[i];

                if (nx >= 0 && nx < width && ny >= 0 && ny < height && 
                    grid[ny][nx] && !visited[ny][nx]) {
                    visited[ny][nx] = true;
                    labelMap[ny][nx] = label;
                    queue.offer(new int[]{nx, ny});
                }
            }
        }
    }

    private boolean[][] dilate(boolean[][] input, int times) {
        int h = input.length;
        int w = input[0].length;
        boolean[][] output = new boolean[h][w];

        for (int t = 0; t < times; t++) {
            for (int y = 1; y < h - 1; y++) {
                for (int x = 1; x < w - 1; x++) {
                    output[y][x] = input[y][x];
                    if (!input[y][x]) {
                        for (int dy = -1; dy <= 1; dy++) {
                            for (int dx = -1; dx <= 1; dx++) {
                                if (input[y + dy][x + dx]) {
                                    output[y][x] = true;
                                    break;
                                }
                            }
                            if (output[y][x]) break;
                        }
                    }
                }
            }
            for (int y = 1; y < h - 1; y++) {
                for (int x = 1; x < w - 1; x++) {
                    input[y][x] = output[y][x];
                }
            }
        }
        return output;
    }

    private boolean[][] erode(boolean[][] input, int times) {
        int h = input.length;
        int w = input[0].length;
        boolean[][] output = new boolean[h][w];

        for (int t = 0; t < times; t++) {
            for (int y = 1; y < h - 1; y++) {
                for (int x = 1; x < w - 1; x++) {
                    boolean allForeground = true;
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dx = -1; dx <= 1; dx++) {
                            if (!input[y + dy][x + dx]) {
                                allForeground = false;
                                break;
                            }
                        }
                        if (!allForeground) break;
                    }
                    output[y][x] = allForeground;
                }
            }
            for (int y = 1; y < h - 1; y++) {
                for (int x = 1; x < w - 1; x++) {
                    input[y][x] = output[y][x];
                }
            }
        }
        return output;
    }

    public void saveResult(BufferedImage image, String path) throws IOException {
        ImageIO.write(image, "png", new File(path));
        System.out.println("Saved to: " + path);
    }

    public static void main(String[] args) {
        try {
            System.out.println("=== Image Segmentation ===");
            
            MomentsThreshold processor = new MomentsThreshold("./image.png");

            BufferedImage binary = processor.binarizeImage();
            processor.saveResult(binary, "./output_moments_threshold.png");

            System.out.println("Detecting contours...");
            BufferedImage contours = processor.detectContours();
            processor.saveResult(contours, "./output_contours.png");

            System.out.println("Performing segmentation...");
            BufferedImage segmentation = processor.performSegmentation();
            processor.saveResult(segmentation, "./output_segmentation.png");

            System.out.println("Done!");

        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}



