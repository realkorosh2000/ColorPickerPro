import javax.swing.*;
import javax.swing.Timer;
import javax.swing.event.ChangeListener;
import javax.xml.parsers.*;
import javax.xml.transform.*;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.*;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.datatransfer.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;

public class ColorPickerPro {
    private TrayIcon trayIcon;
    private SystemTray tray;
    private boolean autoCopy = true;
    private boolean showWindow = true;
    private boolean showRecentColors = true;
    private int maxRecentColors = 10;
    private Robot robot;
    private File settingsFile;
    private File recentColorsFile;
    private LinkedList<Color> recentColors = new LinkedList<>();
    private JFrame colorChooserFrame;
    private JPanel recentColorsPanel;
    
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ColorPickerPro());
    }
    
    public ColorPickerPro() {
        try {
            if (!SystemTray.isSupported()) {
                JOptionPane.showMessageDialog(null, 
                    "System tray not supported!", "Error", 
                    JOptionPane.ERROR_MESSAGE);
                return;
            }
            
            String userHome = System.getProperty("user.home");
            String documentsPath = userHome + File.separator + "Documents" + 
                                   File.separator + "ColorPickerPro";
            File settingsDir = new File(documentsPath);
            if (!settingsDir.exists()) {
                settingsDir.mkdirs();
            }
            
            settingsFile = new File(settingsDir, "Setting.xml");
            recentColorsFile = new File(settingsDir, "RecentColors.xml");
            robot = new Robot();
            loadSettings();
            loadRecentColors();
            setupTrayIcon();
            
        } catch (Exception e) {
            e.printStackTrace();
            showError("Failed to initialize: " + e.getMessage());
        }
    }
    
    private void loadSettings() {
        try {
            if (!settingsFile.exists()) {
                createDefaultSettings();
                return;
            }
            
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(settingsFile);
            doc.getDocumentElement().normalize();
            
            NodeList settings = doc.getElementsByTagName("Setting");
            for (int i = 0; i < settings.getLength(); i++) {
                Node node = settings.item(i);
                if (node.getNodeType() == Node.ELEMENT_NODE) {
                    Element element = (Element) node;
                    autoCopy = Boolean.parseBoolean(getTagValue("AutoCopy", element));
                    showWindow = Boolean.parseBoolean(getTagValue("ShowWindow", element));
                    showRecentColors = Boolean.parseBoolean(getTagValue("ShowRecentColors", element));
                    maxRecentColors = Integer.parseInt(getTagValue("MaxRecentColors", element));
                }
            }
        } catch (Exception e) {
            System.err.println("Error loading settings: " + e.getMessage());
            createDefaultSettings();
        }
    }
    
    private void saveSettings() {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.newDocument();
            
            Element root = doc.createElement("ColorPickerProSettings");
            doc.appendChild(root);
            
            Element setting = doc.createElement("Setting");
            root.appendChild(setting);
            
            addSettingElement(doc, setting, "AutoCopy", String.valueOf(autoCopy));
            addSettingElement(doc, setting, "ShowWindow", String.valueOf(showWindow));
            addSettingElement(doc, setting, "ShowRecentColors", String.valueOf(showRecentColors));
            addSettingElement(doc, setting, "MaxRecentColors", String.valueOf(maxRecentColors));
            
            TransformerFactory transformerFactory = TransformerFactory.newInstance();
            Transformer transformer = transformerFactory.newTransformer();
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");
            
            transformer.transform(new DOMSource(doc), new StreamResult(settingsFile));
            
        } catch (Exception e) {
            System.err.println("Error saving settings: " + e.getMessage());
        }
    }
    
    private void addSettingElement(Document doc, Element parent, String name, String value) {
        Element elem = doc.createElement(name);
        elem.appendChild(doc.createTextNode(value));
        parent.appendChild(elem);
    }
    
    private void createDefaultSettings() {
        autoCopy = true;
        showWindow = true;
        showRecentColors = true;
        maxRecentColors = 10;
        saveSettings();
    }
    
    private void loadRecentColors() {
        try {
            if (!recentColorsFile.exists()) {
                return;
            }
            
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(recentColorsFile);
            doc.getDocumentElement().normalize();
            
            NodeList colors = doc.getElementsByTagName("Color");
            for (int i = 0; i < colors.getLength() && i < maxRecentColors; i++) {
                Node node = colors.item(i);
                if (node.getNodeType() == Node.ELEMENT_NODE) {
                    Element element = (Element) node;
                    int r = Integer.parseInt(getTagValue("Red", element));
                    int g = Integer.parseInt(getTagValue("Green", element));
                    int b = Integer.parseInt(getTagValue("Blue", element));
                    recentColors.add(new Color(r, g, b));
                }
            }
        } catch (Exception e) {
            System.err.println("Error loading recent colors: " + e.getMessage());
        }
    }
    
    private void saveRecentColors() {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.newDocument();
            
            Element root = doc.createElement("RecentColors");
            doc.appendChild(root);
            
            for (Color color : recentColors) {
                Element colorElem = doc.createElement("Color");
                root.appendChild(colorElem);
                
                addSettingElement(doc, colorElem, "Red", String.valueOf(color.getRed()));
                addSettingElement(doc, colorElem, "Green", String.valueOf(color.getGreen()));
                addSettingElement(doc, colorElem, "Blue", String.valueOf(color.getBlue()));
            }
            
            TransformerFactory transformerFactory = TransformerFactory.newInstance();
            Transformer transformer = transformerFactory.newTransformer();
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            
            transformer.transform(new DOMSource(doc), new StreamResult(recentColorsFile));
            
        } catch (Exception e) {
            System.err.println("Error saving recent colors: " + e.getMessage());
        }
    }
    
    private void addToRecentColors(Color color) {
        // Remove if already exists
        recentColors.remove(color);
        // Add to beginning
        recentColors.addFirst(color);
        // Limit size
        if (recentColors.size() > maxRecentColors) {
            recentColors.removeLast();
        }
        saveRecentColors();
        
        // Update recent colors panel if visible
        if (recentColorsPanel != null) {
            updateRecentColorsPanel();
        }
    }
    
    private void updateRecentColorsPanel() {
        if (recentColorsPanel == null) return;
        
        recentColorsPanel.removeAll();
        recentColorsPanel.setLayout(new GridLayout(2, 5, 5, 5));
        
        for (Color color : recentColors) {
            JButton colorBtn = new JButton();
            colorBtn.setBackground(color);
            colorBtn.setPreferredSize(new Dimension(30, 30));
            colorBtn.setToolTipText(String.format("#%02X%02X%02X", 
                color.getRed(), color.getGreen(), color.getBlue()));
            colorBtn.addActionListener(e -> {
                processColor(color);
                if (colorChooserFrame != null) {
                    colorChooserFrame.dispose();
                }
            });
            recentColorsPanel.add(colorBtn);
        }
        
        recentColorsPanel.revalidate();
        recentColorsPanel.repaint();
    }
    
    private String getTagValue(String tag, Element element) {
        NodeList nodeList = element.getElementsByTagName(tag);
        if (nodeList.getLength() > 0) {
            Node node = nodeList.item(0);
            return node.getTextContent();
        }
        return "";
    }
    
    private void setupTrayIcon() {
        try {
            PopupMenu popup = new PopupMenu();
            
            MenuItem pickColorItem = new MenuItem("Pick Color from Screen");
            pickColorItem.addActionListener(e -> startColorPick());
            
            MenuItem colorChooserItem = new MenuItem("Open Color Chooser");
            colorChooserItem.addActionListener(e -> showColorChooserDialog());
            
            MenuItem settingsItem = new MenuItem("Settings");
            settingsItem.addActionListener(e -> showSettings());
            
            MenuItem exitItem = new MenuItem("Exit");
            exitItem.addActionListener(e -> System.exit(0));
            
            popup.add(pickColorItem);
            popup.add(colorChooserItem);
            popup.addSeparator();
            popup.add(settingsItem);
            popup.addSeparator();
            popup.add(exitItem);
            
            Image icon = createTrayIconImage();
            trayIcon = new TrayIcon(icon, "Picker Pro", popup);
            trayIcon.setImageAutoSize(true);
            
            trayIcon.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2) {
                        startColorPick();
                    }
                }
            });
            
            tray = SystemTray.getSystemTray();
            tray.add(trayIcon);
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private Image createTrayIconImage() {
        // Create 64x64 high-res image
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = image.createGraphics();
        
        // Maximum quality settings
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, 
                            RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_RENDERING,
                            RenderingHints.VALUE_RENDER_QUALITY);
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                            RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        
        // Transparent background
        g2d.setColor(new Color(0, 0, 0, 0));
        g2d.fillRect(0, 0, 64, 64);
        
        // ====== EYEDROPPER BODY ======
        // Main dropper shape (gradient blue)
        GradientPaint blueGradient = new GradientPaint(
            16, 12, new Color(0, 150, 255),  // Light blue top
            32, 36, new Color(0, 100, 200),  // Darker blue bottom
            false
        );
        g2d.setPaint(blueGradient);
        
        // Draw dropper body with rounded edges
        RoundRectangle2D body = new RoundRectangle2D.Float(12, 8, 40, 24, 8, 8);
        g2d.fill(body);
        
        // Body outline
        g2d.setColor(new Color(0, 80, 180));
        g2d.setStroke(new BasicStroke(2f));
        g2d.draw(body);
        
        // ====== EYEDROPPER NECK ======
        g2d.setColor(new Color(0, 130, 230));
        g2d.fillRect(28, 32, 8, 12);
        
        // Neck outline
        g2d.setColor(new Color(0, 90, 170));
        g2d.drawRect(28, 32, 8, 12);
        
        // ====== EYEDROPPER TIP ======
        // Red tip with gradient
        GradientPaint redGradient = new GradientPaint(
            28, 44, new Color(255, 80, 80),   // Bright red top
            36, 52, new Color(200, 40, 40),   // Dark red bottom
            false
        );
        g2d.setPaint(redGradient);
        
        Ellipse2D tip = new Ellipse2D.Float(24, 44, 16, 16);
        g2d.fill(tip);
        
        // Tip highlight
        g2d.setColor(new Color(255, 200, 200, 180));
        Ellipse2D highlight = new Ellipse2D.Float(27, 47, 6, 6);
        g2d.fill(highlight);
        
        // Tip outline
        g2d.setColor(new Color(180, 30, 30));
        g2d.setStroke(new BasicStroke(1.5f));
        g2d.draw(tip);
        
        // ====== COLOR DROPLET ======
        // Green droplet with shine
        GradientPaint greenGradient = new GradientPaint(
            44, 20, new Color(100, 255, 100),  // Bright green
            50, 26, new Color(60, 200, 60),    // Darker green
            false
        );
        g2d.setPaint(greenGradient);
        
        // Droplet shape (teardrop)
        Path2D droplet = new Path2D.Float();
        droplet.moveTo(46, 20);
        droplet.curveTo(46, 20, 50, 24, 46, 28);
        droplet.curveTo(42, 28, 42, 24, 46, 20);
        droplet.closePath();
        g2d.fill(droplet);
        
        // Droplet highlight
        g2d.setColor(new Color(255, 255, 255, 220));
        Ellipse2D dropletHighlight = new Ellipse2D.Float(44, 21, 4, 4);
        g2d.fill(dropletHighlight);
        
        // Droplet outline
        g2d.setColor(new Color(40, 160, 40));
        g2d.draw(droplet);
        
        // ====== EYEDROPPER DETAILS ======
        // Metallic shine on body
        g2d.setColor(new Color(255, 255, 255, 100));
        g2d.setStroke(new BasicStroke(1f));
        g2d.drawLine(14, 10, 50, 10);  // Top shine
        g2d.drawLine(14, 30, 50, 30);  // Middle shine
        
        // Reflection on neck
        g2d.drawLine(30, 34, 34, 34);
        g2d.drawLine(30, 38, 34, 38);
        
        // ====== DROP SHADOW ======
        g2d.setColor(new Color(0, 0, 0, 40));
        Ellipse2D shadow = new Ellipse2D.Float(26, 46, 12, 6);
        g2d.fill(shadow);
        
        g2d.dispose();
        
        return image;
    }
    
    private void startColorPick() {
        try {
            JOptionPane.showMessageDialog(null,
                "Click anywhere on screen to pick a color",
                "Picker Pro", JOptionPane.INFORMATION_MESSAGE);
            
            Thread.sleep(500);
            
            PointerInfo pointer = MouseInfo.getPointerInfo();
            Point point = pointer.getLocation();
            
            BufferedImage screen = robot.createScreenCapture(
                new Rectangle(point.x, point.y, 1, 1));
            
            Color color = new Color(screen.getRGB(0, 0));
            processColor(color);
            
        } catch (Exception e) {
            e.printStackTrace();
            showError("Failed to pick color: " + e.getMessage());
        }
    }
    
    // NEW: Color Chooser Dialog like Paint
    private void showColorChooserDialog() {
        if (colorChooserFrame != null) {
            colorChooserFrame.dispose();
        }
        
        colorChooserFrame = new JFrame("Picker Pro - Color Chooser");
        colorChooserFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        colorChooserFrame.setSize(600, 500);
        colorChooserFrame.setLocationRelativeTo(null);
        
        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        
        // Top: Basic Colors
        JPanel basicColorsPanel = new JPanel(new GridLayout(2, 8, 5, 5));
        basicColorsPanel.setBorder(BorderFactory.createTitledBorder("Basic Colors"));
        
        Color[] basicColors = {
            Color.BLACK, Color.WHITE, Color.RED, Color.GREEN, Color.BLUE,
            Color.YELLOW, Color.CYAN, Color.MAGENTA,
            Color.GRAY, Color.DARK_GRAY, Color.LIGHT_GRAY, Color.PINK,
            Color.ORANGE, new Color(139, 69, 19), // Brown
            new Color(128, 0, 128), // Purple
            new Color(0, 128, 0) // Dark Green
        };
        
        for (Color color : basicColors) {
            JButton colorBtn = new JButton();
            colorBtn.setBackground(color);
            colorBtn.setPreferredSize(new Dimension(40, 40));
            colorBtn.addActionListener(e -> processColor(color));
            basicColorsPanel.add(colorBtn);
        }
        
        // Center: Color Mixer (like Paint)
        JPanel mixerPanel = new JPanel(new BorderLayout(5, 5));
        mixerPanel.setBorder(BorderFactory.createTitledBorder("Color Mixer"));
        
        // RGB Sliders
        JPanel sliderPanel = new JPanel(new GridLayout(3, 2, 5, 5));
        
        JSlider redSlider = new JSlider(0, 255, 128);
        JSlider greenSlider = new JSlider(0, 255, 128);
        JSlider blueSlider = new JSlider(0, 255, 128);
        
        JLabel redLabel = new JLabel("Red: 128");
        JLabel greenLabel = new JLabel("Green: 128");
        JLabel blueLabel = new JLabel("Blue: 128");
        
        JPanel previewPanel = new JPanel();
        previewPanel.setPreferredSize(new Dimension(100, 100));
        previewPanel.setBackground(new Color(128, 128, 128));
        previewPanel.setBorder(BorderFactory.createLineBorder(Color.BLACK, 2));
        
        ChangeListener sliderListener = e -> {
            int r = redSlider.getValue();
            int g = greenSlider.getValue();
            int b = blueSlider.getValue();
            redLabel.setText("Red: " + r);
            greenLabel.setText("Green: " + g);
            blueLabel.setText("Blue: " + b);
            previewPanel.setBackground(new Color(r, g, b));
        };
        
        redSlider.addChangeListener(sliderListener);
        greenSlider.addChangeListener(sliderListener);
        blueSlider.addChangeListener(sliderListener);
        
        sliderPanel.add(redLabel);
        sliderPanel.add(redSlider);
        sliderPanel.add(greenLabel);
        sliderPanel.add(greenSlider);
        sliderPanel.add(blueLabel);
        sliderPanel.add(blueSlider);
        
        mixerPanel.add(sliderPanel, BorderLayout.NORTH);
        mixerPanel.add(previewPanel, BorderLayout.CENTER);
        
        // Bottom: Recent Colors
        recentColorsPanel = new JPanel();
        recentColorsPanel.setBorder(BorderFactory.createTitledBorder("Recent Colors"));
        updateRecentColorsPanel();
        
        // Buttons Panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        
        JButton pickFromScreenBtn = new JButton("Pick from Screen");
        pickFromScreenBtn.addActionListener(e -> {
            colorChooserFrame.dispose();
            startColorPick();
        });
        
        JButton useColorBtn = new JButton("Use This Color");
        useColorBtn.addActionListener(e -> {
            Color selectedColor = previewPanel.getBackground();
            processColor(selectedColor);
            colorChooserFrame.dispose();
        });
        
        JButton cancelBtn = new JButton("Cancel");
        cancelBtn.addActionListener(e -> colorChooserFrame.dispose());
        
        buttonPanel.add(pickFromScreenBtn);
        buttonPanel.add(useColorBtn);
        buttonPanel.add(cancelBtn);
        
        // Assemble main panel
        mainPanel.add(basicColorsPanel, BorderLayout.NORTH);
        mainPanel.add(mixerPanel, BorderLayout.CENTER);
        mainPanel.add(recentColorsPanel, BorderLayout.SOUTH);
        
        colorChooserFrame.add(mainPanel, BorderLayout.CENTER);
        colorChooserFrame.add(buttonPanel, BorderLayout.SOUTH);
        colorChooserFrame.setVisible(true);
    }
    
    private void processColor(Color color) {
        addToRecentColors(color);
        
        String hex = String.format("#%02X%02X%02X", 
            color.getRed(), color.getGreen(), color.getBlue());
        String rgb = String.format("RGB(%d, %d, %d)", 
            color.getRed(), color.getGreen(), color.getBlue());
        
        if (autoCopy) {
            copyToClipboard(hex);
            // REMOVE this line: showNotification("Color copied: " + hex);
            // The notification is now inside copyToClipboard()
        } else {
            // Still show what color was picked even if not auto-copied
            showNotification("Color picked: " + hex);
        }
        
        if (showWindow) {
            showColorWindow(color, hex, rgb);
        } else if (!autoCopy) {
            copyToClipboard(hex);
            // REMOVE this line: showNotification("Color copied: " + hex);
        }
    }
    
    private void showColorWindow(Color color, String hex, String rgb) {
        JFrame frame = new JFrame("Picker Pro - Color");
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setSize(350, 250);
        frame.setLocationRelativeTo(null);
        frame.setAlwaysOnTop(true);
        
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        GridBagConstraints gbc = new GridBagConstraints();
        
        // Color display
        JPanel colorPanel = new JPanel();
        colorPanel.setBackground(color);
        colorPanel.setPreferredSize(new Dimension(120, 120));
        colorPanel.setBorder(BorderFactory.createLineBorder(Color.BLACK, 2));
        
        // Color info
        JPanel infoPanel = new JPanel(new GridLayout(4, 1, 5, 5));
        
        JTextField hexField = createColorField("HEX: " + hex);
        JTextField rgbField = createColorField(rgb);
        JTextField hslField = createColorField(getHSLString(color));
        
        JButton paletteBtn = new JButton("Add to Palette");
        paletteBtn.addActionListener(e -> {
            addToRecentColors(color);
            showNotification("Added to recent colors");
        });
        
        infoPanel.add(hexField);
        infoPanel.add(rgbField);
        infoPanel.add(hslField);
        infoPanel.add(paletteBtn);
        
        // Copy buttons
        JPanel buttonPanel = new JPanel(new GridLayout(1, 3, 5, 5));
        
        JButton copyHexBtn = new JButton("Copy HEX");
        copyHexBtn.addActionListener(e -> {
            copyToClipboard(hex);
            showNotification("HEX copied: " + hex);
        });
        
        JButton copyRgbBtn = new JButton("Copy RGB");
        copyRgbBtn.addActionListener(e -> {
            copyToClipboard(rgb);
            showNotification("RGB copied: " + rgb);
        });
        
        JButton copyHslBtn = new JButton("Copy HSL");
        copyHslBtn.addActionListener(e -> {
            String hsl = getHSLString(color);
            copyToClipboard(hsl);
            showNotification("HSL copied: " + hsl);
        });
        
        buttonPanel.add(copyHexBtn);
        buttonPanel.add(copyRgbBtn);
        buttonPanel.add(copyHslBtn);
        
        // Layout
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridheight = 2;
        gbc.insets = new Insets(0, 0, 10, 20);
        panel.add(colorPanel, gbc);
        
        gbc.gridx = 1; gbc.gridy = 0; gbc.gridheight = 1;
        gbc.insets = new Insets(0, 0, 10, 0);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        panel.add(infoPanel, gbc);
        
        gbc.gridy = 1;
        gbc.insets = new Insets(0, 0, 0, 0);
        panel.add(buttonPanel, gbc);
        
        frame.add(panel);
        frame.setVisible(true);
    }
    
    private JTextField createColorField(String text) {
        JTextField field = new JTextField(text);
        field.setEditable(false);
        field.setHorizontalAlignment(JTextField.CENTER);
        field.setFont(new Font("Monospaced", Font.PLAIN, 12));
        return field;
    }
    
    private String getHSLString(Color color) {
        float[] hsb = Color.RGBtoHSB(
            color.getRed(), color.getGreen(), color.getBlue(), null);
        return String.format("HSL(%.0f, %.0f%%, %.0f%%)", 
            hsb[0] * 360, hsb[1] * 100, hsb[2] * 100);
    }
    
    private void showSettings() {
        JFrame settingsFrame = new JFrame("Picker Pro - Settings");
        settingsFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        settingsFrame.setSize(400, 250);
        settingsFrame.setLocationRelativeTo(null);
        
        JPanel panel = new JPanel(new GridLayout(5, 2, 10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        
        JCheckBox autoCopyCheck = new JCheckBox("Auto copy to clipboard", autoCopy);
        JCheckBox showWindowCheck = new JCheckBox("Show color window", showWindow);
        JCheckBox showRecentCheck = new JCheckBox("Show recent colors", showRecentColors);
        
        JLabel maxColorsLabel = new JLabel("Max recent colors:");
        JSpinner maxColorsSpinner = new JSpinner(new SpinnerNumberModel(maxRecentColors, 1, 50, 1));
        
        JButton saveBtn = new JButton("Save Settings");
        JButton clearRecentBtn = new JButton("Clear Recent Colors");
        
        panel.add(autoCopyCheck);
        panel.add(new JLabel()); // Empty
        panel.add(showWindowCheck);
        panel.add(new JLabel());
        panel.add(showRecentCheck);
        panel.add(new JLabel());
        panel.add(maxColorsLabel);
        panel.add(maxColorsSpinner);
        panel.add(saveBtn);
        panel.add(clearRecentBtn);
        
        saveBtn.addActionListener(e -> {
            autoCopy = autoCopyCheck.isSelected();
            showWindow = showWindowCheck.isSelected();
            showRecentColors = showRecentCheck.isSelected();
            maxRecentColors = (int) maxColorsSpinner.getValue();
            saveSettings();
            settingsFrame.dispose();
            showNotification("Settings saved!");
        });
        
        clearRecentBtn.addActionListener(e -> {
            recentColors.clear();
            saveRecentColors();
            if (recentColorsPanel != null) {
                updateRecentColorsPanel();
            }
            showNotification("Recent colors cleared!");
        });
        
        settingsFrame.add(panel);
        settingsFrame.setVisible(true);
    }
    
    private void addToClipboardHistory(String text) {
        // Optional: Keep last 10 copied items
        try {
            File historyFile = new File(System.getProperty("user.home") + 
                File.separator + "Documents" + File.separator + 
                "PickerPro" + File.separator + "ClipboardHistory.txt");
            
            if (!historyFile.getParentFile().exists()) {
                historyFile.getParentFile().mkdirs();
            }
            
            try (PrintWriter out = new PrintWriter(
                    new FileWriter(historyFile, true))) {
                out.println(new Date() + ": " + text);
            }
        } catch (Exception e) {
            // Silent fail - just for debugging
        }
    }
    

    private void copyToClipboard(String text) {
        try {
            StringSelection selection = new StringSelection(text);
            Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
            clipboard.setContents(selection, null);
            showNotification("Copied: " + text);
        } catch (Exception e) {
            showNotification("Copy failed!");
        }
    }
    
    private void showNotification(String message) {
        if (trayIcon != null) {
            trayIcon.displayMessage("Picker Pro", 
                "✓ " + message, 
                TrayIcon.MessageType.INFO);
        }
    }
    
    private void showTemporaryPopup(String message) {
        SwingUtilities.invokeLater(() -> {
            JWindow popup = new JWindow();
            popup.setAlwaysOnTop(true);
            popup.setBackground(new Color(0, 0, 0, 180)); // Semi-transparent
            
            JPanel panel = new JPanel(new BorderLayout());
            panel.setBorder(BorderFactory.createEmptyBorder(10, 15, 10, 15));
            panel.setBackground(new Color(60, 63, 65)); // Dark background
            panel.setForeground(Color.WHITE);
            
            JLabel label = new JLabel("✓ " + message);
            label.setForeground(Color.WHITE);
            label.setFont(new Font("Segoe UI", Font.BOLD, 12));
            panel.add(label, BorderLayout.CENTER);
            
            popup.getContentPane().add(panel);
            popup.pack();
            
            // Position at bottom-right of screen
            Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
            int x = screenSize.width - popup.getWidth() - 20;
            int y = screenSize.height - popup.getHeight() - 80;
            popup.setLocation(x, y);
            
            popup.setVisible(true);
            
            // Auto-close after 2 seconds
            Timer timer = new Timer(2000, e -> popup.dispose());
            timer.setRepeats(false);
            timer.start();
        });
    }
    
    private void showError(String message) {
        if (trayIcon != null) {
            trayIcon.displayMessage("Error", 
                message, TrayIcon.MessageType.ERROR);
        }
    }
}