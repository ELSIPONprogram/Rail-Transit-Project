import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;

public class TransitMapPanel extends JPanel {

    private BufferedImage mapImage;
    private String loadedImageName = "No route image loaded";

    private double zoom = 1.0;
    private double panX = 0.0;
    private double panY = 0.0;
    private Point lastDragPoint;

    public TransitMapPanel() {
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(540, 480));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        tryAutoLoadMapImage();
        attachMouseControls();
    }

    public void zoomIn() {
        zoom = Math.min(4.5, zoom * 1.2);
        repaint();
    }

    public void zoomOut() {
        zoom = Math.max(0.6, zoom / 1.2);
        repaint();
    }

    public void resetView() {
        zoom = 1.0;
        panX = 0.0;
        panY = 0.0;
        repaint();
    }

    public void tryAutoLoadMapImage() {
        String[] candidatePaths = {
                "image_be05db.jpg",
                "route_map.jpg",
                "route_map.png",
                "map.jpg",
                "map.png",
                "src/image_be05db.jpg",
                "src/map.jpg",
                "src/map.png",
                "resources/image_be05db.jpg",
                "resources/map.png"
        };

        for (String path : candidatePaths) {
            File file = new File(path);
            if (file.exists() && file.isFile()) {
                loadMapImage(file);
                return;
            }
        }
    }

    public void loadMapImage(File file) {
        try {
            BufferedImage img = ImageIO.read(file);
            if (img != null) {
                this.mapImage = img;
                this.loadedImageName = file.getName();
                resetView();
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Could not load route image:\n" + ex.getMessage(),
                    "Image Load Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public void promptLoadMapImage() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Select Transit Route Map Image");
        chooser.setFileFilter(new FileNameExtensionFilter("Image Files (*.jpg, *.jpeg, *.png)", "jpg", "jpeg", "png"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            loadMapImage(chooser.getSelectedFile());
        }
    }

    private void attachMouseControls() {
        addMouseWheelListener(e -> {
            if (e.getWheelRotation() < 0) {
                zoomIn();
            } else {
                zoomOut();
            }
        });

        MouseAdapter adapter = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                lastDragPoint = e.getPoint();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (lastDragPoint != null) {
                    panX += e.getX() - lastDragPoint.x;
                    panY += e.getY() - lastDragPoint.y;
                    lastDragPoint = e.getPoint();
                    repaint();
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    resetView();
                }
            }
        };

        addMouseListener(adapter);
        addMouseMotionListener(adapter);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);

        int footerH = 26;
        double panelW = getWidth();
        double panelH = Math.max(100, getHeight() - footerH);

        if (mapImage == null) {
            g2.setColor(new Color(244, 250, 246));
            g2.fillRect(0, 0, getWidth(), (int) panelH);

            g2.setColor(new Color(11, 93, 50));
            g2.setFont(new Font("SansSerif", Font.BOLD, 14));
            String title = "Route Map Picture Not Found";
            FontMetrics fmTitle = g2.getFontMetrics();
            g2.drawString(title, (getWidth() - fmTitle.stringWidth(title)) / 2, (int) (panelH / 2) - 10);

            g2.setColor(new Color(85, 110, 95));
            g2.setFont(new Font("SansSerif", Font.PLAIN, 12));
            String sub = "Place image_be05db.jpg in your project root or click 'Load Picture...' above.";
            FontMetrics fmSub = g2.getFontMetrics();
            g2.drawString(sub, Math.max(16, (getWidth() - fmSub.stringWidth(sub)) / 2), (int) (panelH / 2) + 14);
        } else {
            double imgW = mapImage.getWidth();
            double imgH = mapImage.getHeight();
            double baseScale = Math.min((panelW - 16) / imgW, (panelH - 16) / imgH);
            double drawW = imgW * baseScale * zoom;
            double drawH = imgH * baseScale * zoom;
            double drawX = (panelW - drawW) / 2.0 + panX;
            double drawY = (panelH - drawH) / 2.0 + panY;

            g2.drawImage(mapImage, (int) Math.round(drawX), (int) Math.round(drawY),
                    (int) Math.round(drawW), (int) Math.round(drawH), null);
        }

        // Subtle green-tinted footer strip
        g2.setColor(new Color(238, 247, 241));
        g2.fillRect(0, getHeight() - footerH, getWidth(), footerH);
        g2.setColor(new Color(205, 228, 213));
        g2.drawLine(0, getHeight() - footerH, getWidth(), getHeight() - footerH);

        g2.setColor(new Color(26, 77, 46));
        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        String status = String.format("Map: %s   |   Zoom: %d%%   |   Scroll to zoom, drag to pan, double-click to reset",
                loadedImageName, (int) Math.round(zoom * 100));
        g2.drawString(status, 10, getHeight() - 9);

        g2.dispose();
    }
}