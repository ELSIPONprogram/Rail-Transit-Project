import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.List;

public class TransitRouterApp extends JFrame {

    // Green & White UI Theme Palette
    private static final Color GREEN_DARK    = new Color(11, 93, 50);    // #0B5D32 Header & Primary Text
    private static final Color GREEN_PRIMARY = new Color(10, 156, 76);   // #0A9C4C Sampled Map Green
    private static final Color GREEN_HOVER   = new Color(8, 127, 61);    // #087F3D Button Hover
    private static final Color BG_MINT_SOFT  = new Color(244, 250, 246); // #F4FAF6 App Canvas
    private static final Color CARD_WHITE    = Color.WHITE;
    private static final Color BORDER_SOFT   = new Color(208, 230, 216); // #D0E6D8
    private static final Color TEXT_DARK     = new Color(24, 42, 32);
    private static final Color TEXT_MUTED    = new Color(92, 118, 102);

    // Rail Line Colors (Purple & Orange sampled directly from image_be05db.jpg; Red for LRT-1)
    private static final Color LINE_LRT1_RED    = new Color(211, 47, 47);   // #D32F2F
    private static final Color LINE_LRT2_PURPLE = new Color(122, 65, 172);  // #7A41AC
    private static final Color LINE_MRT3_ORANGE = new Color(228, 161, 1);   // #E4A101
    private static final Color LINE_HUB_GREEN   = new Color(11, 93, 50);    // #0B5D32

    private static final String HEX_LRT1   = "#D32F2F";
    private static final String HEX_LRT2   = "#7A41AC";
    private static final String HEX_MRT3   = "#E4A101";
    private static final String HEX_HUB    = "#0B5D32";

    private final MetroManilaRailRouter router;
    private JComboBox<MetroManilaRailRouter.Station> originCombo;
    private JComboBox<MetroManilaRailRouter.Station> destinationCombo;
    private JLabel datasetLabel;
    private JEditorPane itineraryPane;
    private TransitMapPanel mapPanel;

    public TransitRouterApp(MetroManilaRailRouter router) {
        this.router = router;
        initUI();
    }

    private void initUI() {
        setTitle("Metro Manila Rail Transit Router");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1220, 760);
        setMinimumSize(new Dimension(980, 620));
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(BG_MINT_SOFT);

        // 1. Header Banner (Deep Emerald Green & White)
        root.add(createHeaderPanel(), BorderLayout.NORTH);

        // 2. Main Body Container
        JPanel body = new JPanel(new BorderLayout(14, 14));
        body.setBackground(BG_MINT_SOFT);
        body.setBorder(new EmptyBorder(14, 16, 16, 16));

        body.add(createRouteControlsCard(), BorderLayout.NORTH);
        body.add(createSplitContentArea(), BorderLayout.CENTER);

        root.add(body, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel createHeaderPanel() {
        JPanel header = new JPanel(new BorderLayout(12, 6));
        header.setBackground(GREEN_DARK);
        header.setBorder(new EmptyBorder(14, 20, 14, 20));

        JPanel titleStack = new JPanel();
        titleStack.setOpaque(false);
        titleStack.setLayout(new BoxLayout(titleStack, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("Metro Manila Rail Transit Router");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("SansSerif", Font.BOLD, 21));

        JLabel subtitle = new JLabel("Optimal Multi-Line Pathfinding  •  LRT-1, LRT-2, MRT-3 & Major Interchanges");
        subtitle.setForeground(new Color(205, 238, 217));
        subtitle.setFont(new Font("SansSerif", Font.PLAIN, 12));

        titleStack.add(title);
        titleStack.add(Box.createVerticalStrut(3));
        titleStack.add(subtitle);

        JPanel rightCluster = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        rightCluster.setOpaque(false);

        datasetLabel = new JLabel("Dataset: " + router.getLoadedFile().getName());
        datasetLabel.setForeground(new Color(220, 245, 229));
        datasetLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));

        StyledButton reloadBtn = new StyledButton("Change stations.txt", CARD_WHITE, GREEN_DARK, new Color(230, 245, 236));
        reloadBtn.addActionListener(e -> handleReloadFile());

        rightCluster.add(datasetLabel);
        rightCluster.add(reloadBtn);

        header.add(titleStack, BorderLayout.WEST);
        header.add(rightCluster, BorderLayout.EAST);
        return header;
    }

    private JPanel createRouteControlsCard() {
        JPanel card = createWhiteCard();
        card.setLayout(new BorderLayout(12, 10));
        card.setBorder(new CompoundBorder(
                new LineBorder(BORDER_SOFT, 1, true),
                new EmptyBorder(14, 16, 14, 16)
        ));

        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 6, 4, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        originCombo = new JComboBox<>();
        destinationCombo = new JComboBox<>();
        styleStationCombo(originCombo);
        styleStationCombo(destinationCombo);
        populateStationDropdowns();

        JLabel originLbl = new JLabel("ORIGIN STATION");
        originLbl.setFont(new Font("SansSerif", Font.BOLD, 11));
        originLbl.setForeground(GREEN_DARK);

        JLabel destLbl = new JLabel("DESTINATION STATION");
        destLbl.setFont(new Font("SansSerif", Font.BOLD, 11));
        destLbl.setForeground(GREEN_DARK);

        StyledButton swapBtn = new StyledButton("Swap", new Color(235, 247, 239), GREEN_DARK, new Color(214, 238, 222));
        swapBtn.setPreferredSize(new Dimension(88, 38));
        swapBtn.addActionListener(e -> {
            int oIdx = originCombo.getSelectedIndex();
            originCombo.setSelectedIndex(destinationCombo.getSelectedIndex());
            destinationCombo.setSelectedIndex(oIdx);
        });

        StyledButton calcBtn = new StyledButton("Calculate Route", GREEN_PRIMARY, Color.WHITE, GREEN_HOVER);
        calcBtn.setFont(new Font("SansSerif", Font.BOLD, 13));
        calcBtn.setPreferredSize(new Dimension(160, 38));
        calcBtn.addActionListener(e -> calculateRoute());

        // Row 0: Labels
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.42;
        grid.add(originLbl, gbc);

        gbc.gridx = 1; gbc.gridy = 0; gbc.weightx = 0.0;
        grid.add(Box.createHorizontalStrut(8), gbc);

        gbc.gridx = 2; gbc.gridy = 0; gbc.weightx = 0.42;
        grid.add(destLbl, gbc);

        // Row 1: Dropdowns + Action Buttons
        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0.42;
        grid.add(originCombo, gbc);

        gbc.gridx = 1; gbc.gridy = 1; gbc.weightx = 0.0;
        grid.add(swapBtn, gbc);

        gbc.gridx = 2; gbc.gridy = 1; gbc.weightx = 0.42;
        grid.add(destinationCombo, gbc);

        gbc.gridx = 3; gbc.gridy = 1; gbc.weightx = 0.0;
        grid.add(calcBtn, gbc);

        card.add(grid, BorderLayout.CENTER);
        card.add(createLegendBar(), BorderLayout.SOUTH);
        return card;
    }

    private JPanel createLegendBar() {
        JPanel legend = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        legend.setOpaque(false);
        legend.setBorder(new EmptyBorder(6, 2, 0, 2));

        JLabel label = new JLabel("Rail Line Color Guide:");
        label.setFont(new Font("SansSerif", Font.BOLD, 11));
        label.setForeground(TEXT_MUTED);
        legend.add(label);

        legend.add(createColorPill("LRT-1", LINE_LRT1_RED, Color.WHITE));
        legend.add(createColorPill("LRT-2", LINE_LRT2_PURPLE, Color.WHITE));
        legend.add(createColorPill("MRT-3", LINE_MRT3_ORANGE, new Color(30, 25, 10)));
        legend.add(createColorPill("INTERCHANGE HUB", LINE_HUB_GREEN, Color.WHITE));

        return legend;
    }

    private JLabel createColorPill(String text, Color bg, Color fg) {
        JLabel pill = new JLabel(text);
        pill.setOpaque(true);
        pill.setBackground(bg);
        pill.setForeground(fg);
        pill.setFont(new Font("SansSerif", Font.BOLD, 11));
        pill.setBorder(new EmptyBorder(3, 10, 3, 10));
        return pill;
    }

    private JSplitPane createSplitContentArea() {
        // Left Card: Route Map Picture Viewer
        JPanel mapCard = createWhiteCard();
        mapCard.setLayout(new BorderLayout());

        JPanel mapHeader = new JPanel(new BorderLayout());
        mapHeader.setBackground(CARD_WHITE);
        mapHeader.setBorder(new CompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_SOFT),
                new EmptyBorder(10, 14, 10, 14)
        ));

        JLabel mapTitle = new JLabel("Metro Manila Rail Route Map");
        mapTitle.setFont(new Font("SansSerif", Font.BOLD, 14));
        mapTitle.setForeground(GREEN_DARK);

        mapPanel = new TransitMapPanel();

        JPanel mapControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        mapControls.setOpaque(false);

        StyledButton zoomOutBtn = new StyledButton(" - ", BG_MINT_SOFT, GREEN_DARK, new Color(218, 238, 224));
        zoomOutBtn.addActionListener(e -> mapPanel.zoomOut());

        StyledButton zoomInBtn = new StyledButton(" + ", BG_MINT_SOFT, GREEN_DARK, new Color(218, 238, 224));
        zoomInBtn.addActionListener(e -> mapPanel.zoomIn());

        StyledButton resetBtn = new StyledButton("Reset", BG_MINT_SOFT, GREEN_DARK, new Color(218, 238, 224));
        resetBtn.addActionListener(e -> mapPanel.resetView());

        StyledButton loadPicBtn = new StyledButton("Load Picture...", GREEN_PRIMARY, Color.WHITE, GREEN_HOVER);
        loadPicBtn.addActionListener(e -> mapPanel.promptLoadMapImage());

        mapControls.add(zoomOutBtn);
        mapControls.add(zoomInBtn);
        mapControls.add(resetBtn);
        mapControls.add(loadPicBtn);

        mapHeader.add(mapTitle, BorderLayout.WEST);
        mapHeader.add(mapControls, BorderLayout.EAST);

        mapCard.add(mapHeader, BorderLayout.NORTH);
        mapCard.add(mapPanel, BorderLayout.CENTER);

        // Right Card: Styled Color-Coded Itinerary
        JPanel itineraryCard = createWhiteCard();
        itineraryCard.setLayout(new BorderLayout());

        JPanel itinHeader = new JPanel(new BorderLayout());
        itinHeader.setBackground(CARD_WHITE);
        itinHeader.setBorder(new CompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_SOFT),
                new EmptyBorder(12, 14, 12, 14)
        ));

        JLabel itinTitle = new JLabel("Step-by-Step Travel Itinerary");
        itinTitle.setFont(new Font("SansSerif", Font.BOLD, 14));
        itinTitle.setForeground(GREEN_DARK);
        itinHeader.add(itinTitle, BorderLayout.WEST);

        itineraryPane = new JEditorPane("text/html", "");
        itineraryPane.setEditable(false);
        itineraryPane.setBackground(CARD_WHITE);
        itineraryPane.setBorder(new EmptyBorder(10, 12, 10, 12));
        itineraryPane.setText(buildWelcomeHtml());

        JScrollPane scrollPane = new JScrollPane(itineraryPane);
        scrollPane.setBorder(null);
        scrollPane.getViewport().setBackground(CARD_WHITE);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        itineraryCard.add(itinHeader, BorderLayout.NORTH);
        itineraryCard.add(scrollPane, BorderLayout.CENTER);

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, mapCard, itineraryCard);
        splitPane.setResizeWeight(0.50);
        splitPane.setDividerSize(10);
        splitPane.setBorder(null);
        splitPane.setOpaque(false);
        splitPane.setContinuousLayout(true);
        return splitPane;
    }

    private JPanel createWhiteCard() {
        JPanel panel = new JPanel();
        panel.setBackground(CARD_WHITE);
        panel.setBorder(new LineBorder(BORDER_SOFT, 1, true));
        return panel;
    }

    private void styleStationCombo(JComboBox<MetroManilaRailRouter.Station> combo) {
        combo.setBackground(CARD_WHITE);
        combo.setForeground(TEXT_DARK);
        combo.setFont(new Font("SansSerif", Font.PLAIN, 13));
        combo.setPreferredSize(new Dimension(260, 38));
        combo.setBorder(new LineBorder(BORDER_SOFT, 1, true));
        combo.setRenderer(new StationBadgeRenderer());
    }

    private void populateStationDropdowns() {
        originCombo.removeAllItems();
        destinationCombo.removeAllItems();
        List<MetroManilaRailRouter.Station> stations = router.getAllStations();
        for (MetroManilaRailRouter.Station s : stations) {
            originCombo.addItem(s);
            destinationCombo.addItem(s);
        }
        if (stations.size() > 1) {
            originCombo.setSelectedIndex(0);
            destinationCombo.setSelectedIndex(stations.size() - 1);
        }
    }

    private void calculateRoute() {
        MetroManilaRailRouter.Station origin = (MetroManilaRailRouter.Station) originCombo.getSelectedItem();
        MetroManilaRailRouter.Station dest = (MetroManilaRailRouter.Station) destinationCombo.getSelectedItem();

        if (origin == null || dest == null) {
            itineraryPane.setText(buildMessageHtml("Please select both an origin and a destination station."));
            return;
        }

        MetroManilaRailRouter.RouteResult result = router.findShortestPath(origin.id, dest.id);
        itineraryPane.setText(buildItineraryHtml(result));
        itineraryPane.setCaretPosition(0);
    }

    private void handleReloadFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Select stations.txt");
        chooser.setFileFilter(new FileNameExtensionFilter("Text Files (*.txt)", "txt"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File selected = chooser.getSelectedFile();
            try {
                router.loadFromFile(selected);
                datasetLabel.setText("Dataset: " + selected.getName());
                populateStationDropdowns();
                itineraryPane.setText(buildMessageHtml("Loaded " + router.getAllStations().size()
                        + " stations from <b>" + escapeHtml(selected.getName()) + "</b>. Select your stations and click <b>Calculate Route</b>."));
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Failed to parse file:\n" + ex.getMessage(),
                        "File Load Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private String buildWelcomeHtml() {
        return "<html><body style='font-family: SansSerif, Arial; color: #182A20; background-color: #FFFFFF; margin: 6px;'>"
                + "<div style='background-color: #F4FAF6; border: 1px solid #D0E6D8; padding: 16px;'>"
                + "<div style='font-size: 14px; font-weight: bold; color: #0B5D32; margin-bottom: 6px;'>Ready to Plan Your Trip</div>"
                + "<div style='font-size: 12px; color: #4A6655;'>Choose an <b>Origin</b> and <b>Destination</b> station above and click "
                + "<b style='color: #0A9C4C;'>Calculate Route</b> to view the fastest multi-line itinerary across LRT-1, LRT-2, and MRT-3.</div>"
                + "</div></body></html>";
    }

    private String buildMessageHtml(String msg) {
        return "<html><body style='font-family: SansSerif, Arial; color: #182A20; background-color: #FFFFFF; margin: 6px;'>"
                + "<div style='background-color: #F4FAF6; border: 1px solid #D0E6D8; padding: 14px; font-size: 12px;'>"
                + msg + "</div></body></html>";
    }

    private String buildItineraryHtml(MetroManilaRailRouter.RouteResult result) {
        if (result.path.isEmpty()) {
            return buildMessageHtml("<b style='color: #D32F2F;'>No valid rail route found</b> between the selected stations.");
        }

        MetroManilaRailRouter.Station start = result.path.get(0);
        MetroManilaRailRouter.Station end = result.path.get(result.path.size() - 1);

        StringBuilder html = new StringBuilder();
        html.append("<html><body style='font-family: SansSerif, Arial; color: #182A20; background-color: #FFFFFF; margin: 4px;'>");

        // Route Origin -> Destination Banner
        html.append("<table width='100%' cellpadding='10' cellspacing='0' style='background-color: #F4FAF6; border: 1px solid #D0E6D8; margin-bottom: 10px;'>")
                .append("<tr><td>")
                .append("<div style='font-size: 11px; color: #5C7666; font-weight: bold;'>OPTIMAL ROUTE</div>")
                .append("<div style='font-size: 14px; font-weight: bold; color: #0B5D32; margin-top: 3px;'>")
                .append(escapeHtml(start.name)).append(" ").append(lineBadgeHtml(start.line))
                .append(" &nbsp;&rarr;&nbsp; ")
                .append(escapeHtml(end.name)).append(" ").append(lineBadgeHtml(end.line))
                .append("</div></td></tr></table>");

        // Metric Summary Cards (No fare matrix — Time, Stops, Transfers only)
        html.append("<table width='100%' cellpadding='8' cellspacing='6' style='margin-bottom: 10px;'><tr>")
                .append(metricCellHtml("ESTIMATED TIME", String.format("%.1f min", result.totalMinutes)))
                .append(metricCellHtml("RAIL STOPS", String.valueOf(result.stopCount)))
                .append(metricCellHtml("TRANSFERS", String.valueOf(result.transferCount)))
                .append("</tr></table>");

        if (result.path.size() == 1) {
            html.append("<div style='padding: 10px; background-color: #F4FAF6; border: 1px solid #D0E6D8; font-size: 12px;'>")
                    .append("Origin and destination are the same station.</div></body></html>");
            return html.toString();
        }

        // Step-by-Step Directions
        html.append("<div style='font-size: 12px; font-weight: bold; color: #0B5D32; margin: 8px 0 6px 2px;'>STEP-BY-STEP DIRECTIONS</div>");
        html.append("<table width='100%' cellpadding='8' cellspacing='0' style='border-collapse: collapse;'>");

        int stepNum = 1;
        int idx = 0;
        while (idx < result.edges.size()) {
            MetroManilaRailRouter.Edge edge = result.edges.get(idx);

            if ("TRANSFER".equalsIgnoreCase(edge.type)) {
                MetroManilaRailRouter.Station fromSt = result.path.get(idx);
                double walkMins = 0.0;
                String hubName = null;

                while (idx < result.edges.size() && "TRANSFER".equalsIgnoreCase(result.edges.get(idx).type)) {
                    walkMins += result.edges.get(idx).weightMinutes;
                    MetroManilaRailRouter.Station mid = result.path.get(idx + 1);
                    if (isHubLine(mid.line)) {
                        hubName = mid.name;
                    }
                    idx++;
                }

                MetroManilaRailRouter.Station toSt = result.path.get(idx);
                String viaText = (hubName != null) ? " via <b>" + escapeHtml(hubName) + "</b>" : "";

                html.append("<tr><td style='border-bottom: 1px solid #E5F1E9; background-color: #FAFDFB;'>")
                        .append("<span style='color: #0B5D32; font-weight: bold;'>").append(stepNum++).append(". </span>")
                        .append("<span style='background-color: #0B5D32; color: #FFFFFF; font-size: 10px; font-weight: bold;'>&nbsp;TRANSFER&nbsp;</span> ")
                        .append("Walk from <b>").append(escapeHtml(fromSt.name)).append("</b> ")
                        .append(lineBadgeHtml(fromSt.line))
                        .append(" to <b>").append(escapeHtml(toSt.name)).append("</b> ")
                        .append(lineBadgeHtml(toSt.line))
                        .append(viaText)
                        .append(" <span style='color: #5C7666;'>(").append(String.format("%.1f min", walkMins)).append(")</span>")
                        .append("</td></tr>");
            } else {
                MetroManilaRailRouter.Station boardSt = result.path.get(idx);
                int legStops = 0;
                double legMins = 0.0;
                String activeLine = boardSt.line;

                while (idx < result.edges.size() && !"TRANSFER".equalsIgnoreCase(result.edges.get(idx).type)) {
                    legMins += result.edges.get(idx).weightMinutes;
                    legStops++;
                    idx++;
                }

                MetroManilaRailRouter.Station alightSt = result.path.get(idx);
                String barHex = getLineHex(activeLine);

                html.append("<tr><td style='border-bottom: 1px solid #E5F1E9; border-left: 4px solid ").append(barHex).append(";'>")
                        .append("<span style='color: #0B5D32; font-weight: bold;'>").append(stepNum++).append(". </span>")
                        .append("Board ").append(lineBadgeHtml(activeLine))
                        .append(" at <b>").append(escapeHtml(boardSt.name)).append("</b>")
                        .append(" &rarr; Ride <b>").append(legStops).append(" stop").append(legStops == 1 ? "" : "s").append("</b>")
                        .append(" &rarr; Alight at <b>").append(escapeHtml(alightSt.name)).append("</b>")
                        .append(" <span style='color: #5C7666;'>(").append(String.format("%.1f min", legMins)).append(")</span>")
                        .append("</td></tr>");
            }
        }
        html.append("</table>");

        // Color-Coded Station-by-Station Sequence
        html.append("<div style='font-size: 12px; font-weight: bold; color: #0B5D32; margin: 14px 0 6px 2px;'>STATION SEQUENCE</div>");
        html.append("<table width='100%' cellpadding='5' cellspacing='0' style='border: 1px solid #D0E6D8;'>");

        for (int i = 0; i < result.path.size(); i++) {
            MetroManilaRailRouter.Station st = result.path.get(i);
            String dotHex = getLineHex(st.line);
            String edgeNote = "";
            if (i < result.edges.size()) {
                MetroManilaRailRouter.Edge e = result.edges.get(i);
                edgeNote = String.format("%.1f min (%s)", e.weightMinutes, e.type.toLowerCase());
            } else {
                edgeNote = "Destination";
            }

            html.append("<tr style='background-color: ").append(i % 2 == 0 ? "#FFFFFF" : "#F8FCF9").append(";'>")
                    .append("<td width='16' align='center'><span style='color: ").append(dotHex).append("; font-size: 14px;'>&#9679;</span></td>")
                    .append("<td><b>").append(escapeHtml(st.name)).append("</b> ").append(lineBadgeHtml(st.line)).append("</td>")
                    .append("<td align='right' style='font-size: 11px; color: #5C7666;'>").append(edgeNote).append("</td>")
                    .append("</tr>");
        }

        html.append("</table></body></html>");
        return html.toString();
    }

    private String metricCellHtml(String label, String value) {
        return "<td align='center' style='background-color: #FFFFFF; border: 1px solid #D0E6D8;'>"
                + "<div style='font-size: 10px; font-weight: bold; color: #5C7666;'>" + label + "</div>"
                + "<div style='font-size: 16px; font-weight: bold; color: #0A9C4C; margin-top: 2px;'>" + value + "</div>"
                + "</td>";
    }

    private String lineBadgeHtml(String line) {
        String bg = getLineHex(line);
        String fg = isMrt3(line) ? "#1F1A08" : "#FFFFFF";
        return "<span style='background-color: " + bg + "; color: " + fg + "; font-size: 10px; font-weight: bold;'>"
                + "&nbsp;" + escapeHtml(shortLineTag(line)) + "&nbsp;</span>";
    }

    private static String normalizeLine(String line) {
        return line == null ? "" : line.toUpperCase().replace("-", "").replace(" ", "");
    }

    private static boolean isLrt1(String line) {
        return normalizeLine(line).contains("LRT1");
    }

    private static boolean isLrt2(String line) {
        return normalizeLine(line).contains("LRT2");
    }

    private static boolean isMrt3(String line) {
        return normalizeLine(line).contains("MRT3");
    }

    private static boolean isHubLine(String line) {
        String norm = normalizeLine(line);
        return norm.contains("INTERCHANGE") || norm.contains("HUB") || norm.contains("COMMON");
    }

    private static Color getLineColor(String line) {
        if (isLrt1(line)) return LINE_LRT1_RED;
        if (isLrt2(line)) return LINE_LRT2_PURPLE;
        if (isMrt3(line)) return LINE_MRT3_ORANGE;
        return LINE_HUB_GREEN;
    }

    private static String getLineHex(String line) {
        if (isLrt1(line)) return HEX_LRT1;
        if (isLrt2(line)) return HEX_LRT2;
        if (isMrt3(line)) return HEX_MRT3;
        return HEX_HUB;
    }

    private static String shortLineTag(String line) {
        if (isLrt1(line)) return "LRT-1";
        if (isLrt2(line)) return "LRT-2";
        if (isMrt3(line)) return "MRT-3";
        if (isHubLine(line)) return "HUB";
        return line;
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // Color-coded dropdown renderer showing a rail line badge next to each station
    private static class StationBadgeRenderer extends JPanel implements ListCellRenderer<MetroManilaRailRouter.Station> {
        private final JLabel badge = new JLabel();
        private final JLabel nameLabel = new JLabel();

        StationBadgeRenderer() {
            setLayout(new BorderLayout(8, 0));
            setBorder(new EmptyBorder(5, 8, 5, 8));
            badge.setOpaque(true);
            badge.setFont(new Font("SansSerif", Font.BOLD, 10));
            badge.setHorizontalAlignment(SwingConstants.CENTER);
            badge.setPreferredSize(new Dimension(54, 20));
            nameLabel.setFont(new Font("SansSerif", Font.PLAIN, 13));
            add(badge, BorderLayout.WEST);
            add(nameLabel, BorderLayout.CENTER);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends MetroManilaRailRouter.Station> list,
                                                      MetroManilaRailRouter.Station value,
                                                      int index, boolean isSelected, boolean cellHasFocus) {
            if (value != null) {
                badge.setText(shortLineTag(value.line));
                badge.setBackground(getLineColor(value.line));
                badge.setForeground(isMrt3(value.line) ? new Color(31, 26, 8) : Color.WHITE);
                nameLabel.setText(value.name);
            }
            if (isSelected) {
                setBackground(new Color(225, 245, 232));
                nameLabel.setForeground(GREEN_DARK);
            } else {
                setBackground(CARD_WHITE);
                nameLabel.setForeground(TEXT_DARK);
            }
            return this;
        }
    }

    // Custom rounded button that keeps Green & White styling consistent across OS themes
    private static class StyledButton extends JButton {
        private Color baseBg;
        private Color hoverBg;
        private boolean hovered = false;

        StyledButton(String text, Color bg, Color fg, Color hoverBg) {
            super(text);
            this.baseBg = bg;
            this.hoverBg = hoverBg;
            setForeground(fg);
            setFont(new Font("SansSerif", Font.BOLD, 12));
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(7, 14, 7, 14));

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(hovered ? hoverBg : baseBg);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                File stationsFile = MetroManilaRailRouter.resolveStationsFile();
                MetroManilaRailRouter router = new MetroManilaRailRouter(stationsFile);
                new TransitRouterApp(router).setVisible(true);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(
                        null,
                        "Unable to start Metro Manila Rail Router:\n" + ex.getMessage(),
                        "Startup Error",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        });
    }
}