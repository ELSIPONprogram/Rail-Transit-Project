import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.*;

public class MetroManilaRailRouter {

    // ==================== DOMAIN MODELS ====================

    static class Station {
        final String id;
        final String name;
        final String line;
        final double lat;
        final double lon;

        Station(String id, String name, String line, double lat, double lon) {
            this.id = id;
            this.name = name;
            this.line = line;
            this.lat = lat;
            this.lon = lon;
        }

        @Override
        public String toString() {
            return String.format("%s [%s] (%s)", name, id, line);
        }
    }

    enum EdgeType {
        TRACK,
        TRANSFER
    }

    static class Edge {
        final String toId;
        final double weightMinutes;
        final EdgeType type;
        final String note;

        Edge(String toId, double weightMinutes, EdgeType type, String note) {
            this.toId = toId;
            this.weightMinutes = weightMinutes;
            this.type = type;
            this.note = note;
        }
    }

    static class RouteResult {
        final List<String> stationIds;
        final List<Edge> edgesUsed;
        final double totalMinutes;
        final int heapPushes;
        final int heapPops;

        RouteResult(List<String> stationIds, List<Edge> edgesUsed, double totalMinutes, int heapPushes, int heapPops) {
            this.stationIds = stationIds;
            this.edgesUsed = edgesUsed;
            this.totalMinutes = totalMinutes;
            this.heapPushes = heapPushes;
            this.heapPops = heapPops;
        }
    }

    // ==================== 2D K-D TREE ====================

    static class KDTree {
        private static class Node {
            final Station station;
            final int depth;
            Node left;
            Node right;

            Node(Station station, int depth) {
                this.station = station;
                this.depth = depth;
            }
        }

        private Node root;
        private int lastVisitedNodes;

        KDTree(Collection<Station> stations) {
            List<Station> list = new ArrayList<>(stations);
            this.root = build(list, 0);
        }

        private Node build(List<Station> pts, int depth) {
            if (pts.isEmpty()) return null;
            int axis = depth % 2; // 0 -> lat, 1 -> lon
            pts.sort((a, b) -> axis == 0 ? Double.compare(a.lat, b.lat) : Double.compare(a.lon, b.lon));
            int mid = pts.size() / 2;
            Node node = new Node(pts.get(mid), depth);
            node.left = build(pts.subList(0, mid), depth + 1);
            node.right = build(pts.subList(mid + 1, pts.size()), depth + 1);
            return node;
        }

        Station nearest(double targetLat, double targetLon) {
            lastVisitedNodes = 0;
            if (root == null) return null;
            BestMatch best = new BestMatch(root.station, haversineKm(targetLat, targetLon, root.station.lat, root.station.lon));
            nearestRec(root, targetLat, targetLon, best);
            return best.station;
        }

        int getLastVisitedNodes() {
            return lastVisitedNodes;
        }

        private static class BestMatch {
            Station station;
            double distKm;

            BestMatch(Station station, double distKm) {
                this.station = station;
                this.distKm = distKm;
            }
        }

        private void nearestRec(Node node, double lat, double lon, BestMatch best) {
            if (node == null) return;
            lastVisitedNodes++;

            double d = haversineKm(lat, lon, node.station.lat, node.station.lon);
            if (d < best.distKm) {
                best.distKm = d;
                best.station = node.station;
            }

            int axis = node.depth % 2;
            double delta = (axis == 0) ? (lat - node.station.lat) : (lon - node.station.lon);
            Node first = delta < 0 ? node.left : node.right;
            Node second = delta < 0 ? node.right : node.left;

            nearestRec(first, lat, lon, best);

            double approxAxisKm = Math.abs(delta) * 111.0;
            if (approxAxisKm < best.distKm) {
                nearestRec(second, lat, lon, best);
            }
        }

        static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
            final double R = 6371.0;
            double dLat = Math.toRadians(lat2 - lat1);
            double dLon = Math.toRadians(lon2 - lon1);
            double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                    + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                    * Math.sin(dLon / 2) * Math.sin(dLon / 2);
            return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        }
    }

    // ==================== CUSTOM BINARY MIN-HEAP ====================

    static class MinHeapPriorityQueue {
        private static class Entry implements Comparable<Entry> {
            final String stationId;
            final double cost;

            Entry(String stationId, double cost) {
                this.stationId = stationId;
                this.cost = cost;
            }

            @Override
            public int compareTo(Entry other) {
                return Double.compare(this.cost, other.cost);
            }
        }

        private final List<Entry> heap = new ArrayList<>();
        int pushes = 0;
        int pops = 0;

        boolean isEmpty() {
            return heap.isEmpty();
        }

        void push(String stationId, double cost) {
            pushes++;
            heap.add(new Entry(stationId, cost));
            siftUp(heap.size() - 1);
        }

        Entry pop() {
            if (heap.isEmpty()) return null;
            pops++;
            Entry top = heap.get(0);
            Entry last = heap.remove(heap.size() - 1);
            if (!heap.isEmpty()) {
                heap.set(0, last);
                siftDown(0);
            }
            return top;
        }

        private void siftUp(int idx) {
            while (idx > 0) {
                int parent = (idx - 1) / 2;
                if (heap.get(idx).compareTo(heap.get(parent)) < 0) {
                    Collections.swap(heap, idx, parent);
                    idx = parent;
                } else {
                    break;
                }
            }
        }

        private void siftDown(int idx) {
            int n = heap.size();
            while (true) {
                int smallest = idx;
                int left = 2 * idx + 1;
                int right = 2 * idx + 2;
                if (left < n && heap.get(left).compareTo(heap.get(smallest)) < 0) smallest = left;
                if (right < n && heap.get(right).compareTo(heap.get(smallest)) < 0) smallest = right;
                if (smallest != idx) {
                    Collections.swap(heap, idx, smallest);
                    idx = smallest;
                } else {
                    break;
                }
            }
        }
    }

    // ==================== GRAPH & ROUTER ====================

    private final Map<String, Station> stations = new LinkedHashMap<>();
    private final Map<String, List<Edge>> adjList = new HashMap<>();
    private KDTree kdTree;

    public void loadData(String stationsCsvPath, String edgesCsvPath) {
        File sFile = new File(stationsCsvPath);
        File eFile = new File(edgesCsvPath);

        if (sFile.exists() && eFile.exists()) {
            try {
                loadStationsCsv(sFile);
                loadEdgesCsv(eFile);
                System.out.println("[Data] Loaded stations and edges from CSV files.");
            } catch (IOException ex) {
                System.out.println("[Data] CSV read error (" + ex.getMessage() + "). Falling back to built-in dataset.");
                loadBuiltInDataset();
            }
        } else {
            System.out.println("[Data] CSV files not found in working directory. Using built-in Metro Manila rail dataset.");
            loadBuiltInDataset();
        }

        this.kdTree = new KDTree(stations.values());
    }

    private void loadStationsCsv(File file) throws IOException {
        stations.clear();
        adjList.clear();
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line = br.readLine();
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] parts = line.split(",");
                if (parts.length >= 5) {
                    Station s = new Station(
                            parts[0].trim(),
                            parts[1].trim(),
                            parts[2].trim(),
                            Double.parseDouble(parts[3].trim()),
                            Double.parseDouble(parts[4].trim())
                    );
                    stations.put(s.id, s);
                    adjList.put(s.id, new ArrayList<>());
                }
            }
        }
    }

    private void loadEdgesCsv(File file) throws IOException {
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line = br.readLine();
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] parts = line.split(",");
                if (parts.length >= 4) {
                    String from = parts[0].trim();
                    String to = parts[1].trim();
                    double weight = Double.parseDouble(parts[2].trim());
                    EdgeType type = EdgeType.valueOf(parts[3].trim().toUpperCase());
                    String note = parts.length >= 5 ? parts[4].trim() : "";
                    addUndirectedOrDirectedEdge(from, to, weight, type, note, type == EdgeType.TRACK);
                }
            }
        }
    }

    private void addUndirectedOrDirectedEdge(String from, String to, double weight, EdgeType type, String note, boolean bidirectional) {
        if (!stations.containsKey(from) || !stations.containsKey(to)) return;
        adjList.get(from).add(new Edge(to, weight, type, note));
        if (bidirectional) {
            adjList.get(to).add(new Edge(from, weight, type, note));
        }
    }

    private void loadBuiltInDataset() {
        stations.clear();
        adjList.clear();

        // LRT-1
        addStation("L1_FPJ", "Fernando Poe Jr.", "LRT-1", 14.6575, 121.0211);
        addStation("L1_BAL", "Balintawak", "LRT-1", 14.6575, 121.0038);
        addStation("L1_MON", "Monumento", "LRT-1", 14.6545, 120.9840);
        addStation("L1_DJ", "Doroteo Jose", "LRT-1", 14.6054, 120.9819);
        addStation("L1_UN", "UN Avenue", "LRT-1", 14.5824, 120.9846);
        addStation("L1_EDSA", "EDSA (LRT-1)", "LRT-1", 14.5387, 121.0006);
        addStation("L1_BAC", "Baclaran", "LRT-1", 14.5343, 120.9985);

        // LRT-2
        addStation("L2_REC", "Recto", "LRT-2", 14.6036, 120.9834);
        addStation("L2_LEG", "Legarda", "LRT-2", 14.6009, 120.9921);
        addStation("L2_VMA", "V. Mapa", "LRT-2", 14.6041, 121.0172);
        addStation("L2_CUB", "Araneta Center-Cubao (LRT-2)", "LRT-2", 14.6227, 121.0527);
        addStation("L2_MAR", "Marikina-Pasig", "LRT-2", 14.6275, 121.0846);
        addStation("L2_ANT", "Antipolo", "LRT-2", 14.6246, 121.1112);

        // MRT-3
        addStation("M3_NAV", "North Avenue", "MRT-3", 14.6522, 121.0324);
        addStation("M3_QAV", "Quezon Avenue", "MRT-3", 14.6425, 121.0389);
        addStation("M3_CUB", "Araneta Center-Cubao (MRT-3)", "MRT-3", 14.6196, 121.0510);
        addStation("M3_ORT", "Ortigas", "MRT-3", 14.5880, 121.0566);
        addStation("M3_SHW", "Shaw Boulevard", "MRT-3", 14.5813, 121.0535);
        addStation("M3_BON", "Boni", "MRT-3", 14.5739, 121.0480);
        addStation("M3_GUA", "Guadalupe", "MRT-3", 14.5668, 121.0456);
        addStation("M3_TAF", "Taft Avenue", "MRT-3", 14.5378, 121.0018);

        // LRT-1 track segments
        addUndirectedOrDirectedEdge("L1_FPJ", "L1_BAL", 4.0, EdgeType.TRACK, "LRT-1", true);
        addUndirectedOrDirectedEdge("L1_BAL", "L1_MON", 4.5, EdgeType.TRACK, "LRT-1", true);
        addUndirectedOrDirectedEdge("L1_MON", "L1_DJ", 12.0, EdgeType.TRACK, "LRT-1", true);
        addUndirectedOrDirectedEdge("L1_DJ", "L1_UN", 6.0, EdgeType.TRACK, "LRT-1", true);
        addUndirectedOrDirectedEdge("L1_UN", "L1_EDSA", 10.5, EdgeType.TRACK, "LRT-1", true);
        addUndirectedOrDirectedEdge("L1_EDSA", "L1_BAC", 3.0, EdgeType.TRACK, "LRT-1", true);

        // LRT-2 track segments
        addUndirectedOrDirectedEdge("L2_REC", "L2_LEG", 3.0, EdgeType.TRACK, "LRT-2", true);
        addUndirectedOrDirectedEdge("L2_LEG", "L2_VMA", 5.5, EdgeType.TRACK, "LRT-2", true);
        addUndirectedOrDirectedEdge("L2_VMA", "L2_CUB", 7.0, EdgeType.TRACK, "LRT-2", true);
        addUndirectedOrDirectedEdge("L2_CUB", "L2_MAR", 7.5, EdgeType.TRACK, "LRT-2", true);
        addUndirectedOrDirectedEdge("L2_MAR", "L2_ANT", 5.0, EdgeType.TRACK, "LRT-2", true);

        // MRT-3 track segments
        addUndirectedOrDirectedEdge("M3_NAV", "M3_QAV", 3.0, EdgeType.TRACK, "MRT-3", true);
        addUndirectedOrDirectedEdge("M3_QAV", "M3_CUB", 6.0, EdgeType.TRACK, "MRT-3", true);
        addUndirectedOrDirectedEdge("M3_CUB", "M3_ORT", 7.5, EdgeType.TRACK, "MRT-3", true);
        addUndirectedOrDirectedEdge("M3_ORT", "M3_SHW", 3.0, EdgeType.TRACK, "MRT-3", true);
        addUndirectedOrDirectedEdge("M3_SHW", "M3_BON", 3.5, EdgeType.TRACK, "MRT-3", true);
        addUndirectedOrDirectedEdge("M3_BON", "M3_GUA", 3.0, EdgeType.TRACK, "MRT-3", true);
        addUndirectedOrDirectedEdge("M3_GUA", "M3_TAF", 8.0, EdgeType.TRACK, "MRT-3", true);

        // Interchange transfer edges
        addUndirectedOrDirectedEdge("L1_DJ", "L2_REC", 6.0, EdgeType.TRANSFER, "Doroteo Jose <-> Recto walkway", true);
        addUndirectedOrDirectedEdge("L2_CUB", "M3_CUB", 8.0, EdgeType.TRANSFER, "Gateway Mall / Farmers walkway", true);
        addUndirectedOrDirectedEdge("L1_EDSA", "M3_TAF", 7.5, EdgeType.TRANSFER, "EDSA <-> Taft footbridge transfer", true);
    }

    private void addStation(String id, String name, String line, double lat, double lon) {
        stations.put(id, new Station(id, name, line, lat, lon));
        adjList.put(id, new ArrayList<>());
    }

    public void printStations() {
        System.out.println("\n=== AVAILABLE STATIONS ===");
        int idx = 1;
        for (Station s : stations.values()) {
            System.out.printf("%2d. %-10s | %-30s | %s%n", idx++, s.id, s.name, s.line);
        }
    }

    public Station findNearestStationKD(double lat, double lon) {
        return kdTree.nearest(lat, lon);
    }

    public Station findNearestStationLinear(double lat, double lon) {
        Station best = null;
        double bestDist = Double.POSITIVE_INFINITY;
        for (Station s : stations.values()) {
            double d = KDTree.haversineKm(lat, lon, s.lat, s.lon);
            if (d < bestDist) {
                bestDist = d;
                best = s;
            }
        }
        return best;
    }

    public RouteResult findShortestRoute(String startId, String goalId) {
        if (!stations.containsKey(startId) || !stations.containsKey(goalId)) {
            throw new IllegalArgumentException("Invalid origin or destination station ID.");
        }

        Map<String, Double> dist = new HashMap<>();
        Map<String, String> prevNode = new HashMap<>();
        Map<String, Edge> prevEdge = new HashMap<>();
        Set<String> visited = new HashSet<>();

        for (String id : stations.keySet()) {
            dist.put(id, Double.POSITIVE_INFINITY);
        }
        dist.put(startId, 0.0);

        MinHeapPriorityQueue pq = new MinHeapPriorityQueue();
        pq.push(startId, 0.0);

        while (!pq.isEmpty()) {
            MinHeapPriorityQueue.Entry current = pq.pop();
            String u = current.stationId;
            if (visited.contains(u)) continue;
            visited.add(u);

            if (u.equals(goalId)) break;

            for (Edge edge : adjList.get(u)) {
                if (visited.contains(edge.toId)) continue;
                double nextCost = dist.get(u) + edge.weightMinutes;
                if (nextCost < dist.get(edge.toId)) {
                    dist.put(edge.toId, nextCost);
                    prevNode.put(edge.toId, u);
                    prevEdge.put(edge.toId, edge);
                    pq.push(edge.toId, nextCost);
                }
            }
        }

        if (Double.isInfinite(dist.get(goalId))) {
            return new RouteResult(List.of(), List.of(), Double.POSITIVE_INFINITY, pq.pushes, pq.pops);
        }

        LinkedList<String> path = new LinkedList<>();
        LinkedList<Edge> edges = new LinkedList<>();
        String curr = goalId;
        while (curr != null) {
            path.addFirst(curr);
            if (prevEdge.containsKey(curr)) {
                edges.addFirst(prevEdge.get(curr));
            }
            curr = prevNode.get(curr);
        }

        return new RouteResult(path, edges, dist.get(goalId), pq.pushes, pq.pops);
    }

    public void printItinerary(RouteResult result) {
        if (result.stationIds.isEmpty()) {
            System.out.println("No route found between the specified stations.");
            return;
        }
        if (result.stationIds.size() == 1) {
            Station only = stations.get(result.stationIds.get(0));
            System.out.printf("Initial and final destinations are the same: %s (0.0 mins)%n", only);
            return;
        }

        System.out.println("\n=== STEP-BY-STEP ITINERARY ===");
        for (int i = 0; i < result.edgesUsed.size(); i++) {
            Station from = stations.get(result.stationIds.get(i));
            Station to = stations.get(result.stationIds.get(i + 1));
            Edge e = result.edgesUsed.get(i);

            if (e.type == EdgeType.TRACK) {
                System.out.printf("%d. Ride %s: %s -> %s (%.1f min)%n",
                        i + 1, from.line, from.name, to.name, e.weightMinutes);
            } else {
                System.out.printf("%d. TRANSFER (%s): %s -> %s (+%.1f min penalty)%n",
                        i + 1, e.note, from, to, e.weightMinutes);
            }
        }
        System.out.printf("Total Estimated Time: %.1f minutes | Heap Pushes: %d, Pops: %d%n",
                result.totalMinutes, result.heapPushes, result.heapPops);
    }

    // ==================== INTERACTIVE SELECTION HELPERS ====================

    private Station promptForStation(Scanner scanner, String label) {
        List<Station> stationList = new ArrayList<>(stations.values());
        while (true) {
            System.out.printf("Enter %s station (number 1-%d, station ID like L1_DJ, or station name): ",
                    label, stationList.size());
            String input = scanner.nextLine().trim();
            if (input.isEmpty()) continue;

            // 1. Match by list number
            try {
                int num = Integer.parseInt(input);
                if (num >= 1 && num <= stationList.size()) {
                    return stationList.get(num - 1);
                }
            } catch (NumberFormatException ignored) {
            }

            // 2. Match by exact ID (case-insensitive)
            for (Station s : stationList) {
                if (s.id.equalsIgnoreCase(input)) {
                    return s;
                }
            }

            // 3. Match by partial/full station name (case-insensitive)
            List<Station> nameMatches = new ArrayList<>();
            for (Station s : stationList) {
                if (s.name.toLowerCase().contains(input.toLowerCase())) {
                    nameMatches.add(s);
                }
            }
            if (nameMatches.size() == 1) {
                return nameMatches.get(0);
            } else if (nameMatches.size() > 1) {
                System.out.println("Multiple stations matched \"" + input + "\":");
                for (int i = 0; i < nameMatches.size(); i++) {
                    System.out.printf("  %d) %s%n", i + 1, nameMatches.get(i));
                }
                System.out.print("Pick match number (or press Enter to try again): ");
                String pick = scanner.nextLine().trim();
                try {
                    int idx = Integer.parseInt(pick);
                    if (idx >= 1 && idx <= nameMatches.size()) {
                        return nameMatches.get(idx - 1);
                    }
                } catch (NumberFormatException ignored) {
                }
            }

            System.out.println("Station not found. Type 'list' to view all stations or try again.");
            if (input.equalsIgnoreCase("list")) {
                printStations();
            }
        }
    }

    private Station promptForCoordinatesStation(Scanner scanner, String label) {
        while (true) {
            try {
                System.out.printf("Enter %s latitude (e.g., 14.6042): ", label);
                double lat = Double.parseDouble(scanner.nextLine().trim());
                System.out.printf("Enter %s longitude (e.g., 120.9825): ", label);
                double lon = Double.parseDouble(scanner.nextLine().trim());

                Station nearest = findNearestStationKD(lat, lon);
                double distKm = KDTree.haversineKm(lat, lon, nearest.lat, nearest.lon);
                System.out.printf("Nearest station to (%.4f, %.4f): %s (%.2f km away, %d K-D nodes visited)%n",
                        lat, lon, nearest, distKm, kdTree.getLastVisitedNodes());
                return nearest;
            } catch (NumberFormatException ex) {
                System.out.println("Invalid numeric coordinates. Please enter valid decimal numbers.");
            }
        }
    }

    public void runInteractiveMenu() {
        Scanner scanner = new Scanner(System.in);
        while (true) {
            System.out.println("\n=== METRO MANILA RAIL TRANSIT ROUTER ===");
            System.out.println("1. Plan Route (Select Initial & Final Station by ID, Number, or Name)");
            System.out.println("2. Plan Route from GPS Coordinates (K-D Tree Nearest Station)");
            System.out.println("3. Show All Stations");
            System.out.println("4. Run Baseline vs. Advanced Benchmark");
            System.out.println("5. Exit");
            System.out.print("Choose an option: ");

            String choice = scanner.nextLine().trim();
            switch (choice) {
                case "1" -> {
                    printStations();
                    Station origin = promptForStation(scanner, "INITIAL (origin)");
                    Station destination = promptForStation(scanner, "FINAL (destination)");
                    RouteResult result = findShortestRoute(origin.id, destination.id);
                    printItinerary(result);
                }
                case "2" -> {
                    Station origin = promptForCoordinatesStation(scanner, "INITIAL");
                    Station destination = promptForCoordinatesStation(scanner, "FINAL");
                    RouteResult result = findShortestRoute(origin.id, destination.id);
                    printItinerary(result);
                }
                case "3" -> printStations();
                case "4" -> runBenchmarkComparison();
                case "5" -> {
                    System.out.println("Exiting router. Safe travels!");
                    return;
                }
                default -> System.out.println("Invalid option. Please choose 1–5.");
            }
        }
    }

    // ==================== BASELINE COMPARISON ====================

    public void runBenchmarkComparison() {
        List<String> ids = new ArrayList<>(stations.keySet());
        int n = ids.size();
        Map<String, Integer> idxMap = new HashMap<>();
        for (int i = 0; i < n; i++) idxMap.put(ids.get(i), i);

        long matrixStartNs = System.nanoTime();
        double[][] matrix = new double[n][n];
        for (int i = 0; i < n; i++) {
            Arrays.fill(matrix[i], Double.POSITIVE_INFINITY);
            matrix[i][i] = 0.0;
        }
        int edgeCount = 0;
        for (Map.Entry<String, List<Edge>> entry : adjList.entrySet()) {
            int u = idxMap.get(entry.getKey());
            for (Edge e : entry.getValue()) {
                int v = idxMap.get(e.toId);
                matrix[u][v] = Math.min(matrix[u][v], e.weightMinutes);
                edgeCount++;
            }
        }

        int queries = 200;
        Random rng = new Random(42);
        for (int q = 0; q < queries; q++) {
            runMatrixDijkstra(matrix, rng.nextInt(n), rng.nextInt(n));
        }
        long matrixElapsedUs = (System.nanoTime() - matrixStartNs) / 1_000;

        long heapStartNs = System.nanoTime();
        rng = new Random(42);
        for (int q = 0; q < queries; q++) {
            findShortestRoute(ids.get(rng.nextInt(n)), ids.get(rng.nextInt(n)));
        }
        long heapElapsedUs = (System.nanoTime() - heapStartNs) / 1_000;

        double sampleLat = 14.5995;
        double sampleLon = 120.9842;
        long kdStartNs = System.nanoTime();
        Station kdRes = null;
        for (int i = 0; i < 1000; i++) kdRes = findNearestStationKD(sampleLat, sampleLon);
        long kdTimeUs = (System.nanoTime() - kdStartNs) / 1_000;

        long linStartNs = System.nanoTime();
        Station linRes = null;
        for (int i = 0; i < 1000; i++) linRes = findNearestStationLinear(sampleLat, sampleLon);
        long linTimeUs = (System.nanoTime() - linStartNs) / 1_000;

        System.out.println("\n=== BENCHMARK SUMMARY (V=" + n + ", E=" + edgeCount + ", Queries=" + queries + ") ===");
        System.out.printf("Adjacency Matrix + Linear Scan: %d us%n", matrixElapsedUs);
        System.out.printf("Adjacency List + Min-Heap:     %d us%n", heapElapsedUs);
        System.out.printf("Nearest Station (1,000 runs):  K-D Tree -> %s (%d us, %d nodes) vs Linear -> %s (%d us)%n",
                kdRes, kdTimeUs, kdTree.getLastVisitedNodes(), linRes, linTimeUs);
    }

    private double runMatrixDijkstra(double[][] matrix, int src, int dst) {
        int n = matrix.length;
        double[] dist = new double[n];
        boolean[] visited = new boolean[n];
        Arrays.fill(dist, Double.POSITIVE_INFINITY);
        dist[src] = 0.0;

        for (int iter = 0; iter < n; iter++) {
            int u = -1;
            double best = Double.POSITIVE_INFINITY;
            for (int i = 0; i < n; i++) {
                if (!visited[i] && dist[i] < best) {
                    best = dist[i];
                    u = i;
                }
            }
            if (u == -1 || u == dst) break;
            visited[u] = true;

            for (int v = 0; v < n; v++) {
                if (!visited[v] && !Double.isInfinite(matrix[u][v])) {
                    double next = dist[u] + matrix[u][v];
                    if (next < dist[v]) dist[v] = next;
                }
            }
        }
        return dist[dst];
    }

    // ==================== MAIN ENTRYPOINT ====================

    public static void main(String[] args) {
        MetroManilaRailRouter router = new MetroManilaRailRouter();
        router.loadData("stations.csv", "edges.csv");
        router.runInteractiveMenu();
    }
}