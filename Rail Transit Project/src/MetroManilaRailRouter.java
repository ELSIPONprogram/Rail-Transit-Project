import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.*;

public class MetroManilaRailRouter {

    public static class Station {
        public final String id;
        public final String name;
        public final String line;

        public Station(String id, String name, String line) {
            this.id = id;
            this.name = name;
            this.line = line;
        }

        @Override
        public String toString() {
            return name + " (" + line + ")";
        }
    }

    public static class Edge {
        public final String fromId;
        public final String toId;
        public final double weightMinutes;
        public final String type; // "TRACK" or "TRANSFER"

        public Edge(String fromId, String toId, double weightMinutes, String type) {
            this.fromId = fromId;
            this.toId = toId;
            this.weightMinutes = weightMinutes;
            this.type = type;
        }
    }

    public static class RouteResult {
        public final List<Station> path;
        public final List<Edge> edges;
        public final double totalMinutes;
        public final int transferCount;
        public final int stopCount;

        public RouteResult(List<Station> path, List<Edge> edges, double totalMinutes, int transferCount, int stopCount) {
            this.path = path;
            this.edges = edges;
            this.totalMinutes = totalMinutes;
            this.transferCount = transferCount;
            this.stopCount = stopCount;
        }
    }

    // Custom Binary Min-Heap for O(log V) Dijkstra frontier extraction
    private static class MinHeap {
        private static class HeapNode {
            final String stationId;
            final double cost;

            HeapNode(String stationId, double cost) {
                this.stationId = stationId;
                this.cost = cost;
            }
        }

        private final List<HeapNode> heap = new ArrayList<>();

        public void insert(String stationId, double cost) {
            heap.add(new HeapNode(stationId, cost));
            siftUp(heap.size() - 1);
        }

        public HeapNode extractMin() {
            if (heap.isEmpty()) return null;
            HeapNode min = heap.get(0);
            HeapNode last = heap.remove(heap.size() - 1);
            if (!heap.isEmpty()) {
                heap.set(0, last);
                siftDown(0);
            }
            return min;
        }

        public boolean isEmpty() {
            return heap.isEmpty();
        }

        private void siftUp(int idx) {
            while (idx > 0) {
                int parent = (idx - 1) / 2;
                if (heap.get(idx).cost < heap.get(parent).cost) {
                    swap(idx, parent);
                    idx = parent;
                } else {
                    break;
                }
            }
        }

        private void siftDown(int idx) {
            int size = heap.size();
            while (true) {
                int left = 2 * idx + 1;
                int right = 2 * idx + 2;
                int smallest = idx;

                if (left < size && heap.get(left).cost < heap.get(smallest).cost) {
                    smallest = left;
                }
                if (right < size && heap.get(right).cost < heap.get(smallest).cost) {
                    smallest = right;
                }
                if (smallest != idx) {
                    swap(idx, smallest);
                    idx = smallest;
                } else {
                    break;
                }
            }
        }

        private void swap(int i, int j) {
            HeapNode tmp = heap.get(i);
            heap.set(i, heap.get(j));
            heap.set(j, tmp);
        }
    }

    private final Map<String, Station> stationsById = new LinkedHashMap<>();
    private final Map<String, List<Edge>> adjacencyList = new HashMap<>();
    private File loadedFile;

    public static File resolveStationsFile() throws FileNotFoundException {
        String[] candidatePaths = {
                "stations.txt",
                "src/stations.txt",
                "resources/stations.txt"
        };

        for (String path : candidatePaths) {
            File file = new File(path);
            if (file.exists() && file.isFile()) {
                return file;
            }
        }

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Select stations.txt");
        chooser.setFileFilter(new FileNameExtensionFilter("Text Files (*.txt)", "txt"));
        if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
            return chooser.getSelectedFile();
        }

        throw new FileNotFoundException("Could not locate stations.txt in project root or src/.");
    }

    public MetroManilaRailRouter() throws IOException {
        this(resolveStationsFile());
    }

    public MetroManilaRailRouter(File stationsFile) throws IOException {
        loadFromFile(stationsFile);
    }

    public void loadFromFile(File file) throws IOException {
        stationsById.clear();
        adjacencyList.clear();

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("//") || line.startsWith("[")) {
                    continue;
                }

                String[] rawParts = line.contains("|") ? line.split("\\|") : line.split(",");
                String[] parts = new String[rawParts.length];
                for (int i = 0; i < rawParts.length; i++) {
                    parts[i] = rawParts[i].trim();
                }

                if (isHeaderRow(parts[0])) {
                    continue;
                }

                if (parts[0].equalsIgnoreCase("STATION") && parts.length >= 4) {
                    addStation(parts[1], parts[2], parts[3]);
                } else if (parts[0].equalsIgnoreCase("EDGE") && parts.length >= 4) {
                    String type = parts.length >= 5 ? parts[4] : "TRACK";
                    addBidirectionalEdgeIfMissing(parts[1], parts[2], parts[3], type);
                } else if (parts.length >= 3 && isNumeric(parts[2])) {
                    String type = parts.length >= 4 ? parts[3] : "TRACK";
                    addBidirectionalEdgeIfMissing(parts[0], parts[1], parts[2], type);
                } else if (parts.length >= 3) {
                    addStation(parts[0], parts[1], parts[2]);
                }
            }
        }

        if (stationsById.isEmpty()) {
            throw new IOException("No valid station records were parsed from: " + file.getAbsolutePath());
        }

        this.loadedFile = file;
    }

    private boolean isHeaderRow(String firstCol) {
        String lower = firstCol.toLowerCase();
        return lower.equals("id") || lower.equals("station_id") || lower.equals("from") || lower.equals("from_id");
    }

    private boolean isNumeric(String val) {
        try {
            Double.parseDouble(val);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private void addStation(String id, String name, String line) {
        Station st = new Station(id, name, line);
        stationsById.put(id, st);
        adjacencyList.putIfAbsent(id, new ArrayList<>());
    }

    private void addBidirectionalEdgeIfMissing(String fromId, String toId, String weightStr, String type) {
        try {
            double weight = Double.parseDouble(weightStr);
            if (!stationsById.containsKey(fromId) || !stationsById.containsKey(toId)) {
                return;
            }
            addDirectedEdgeIfMissing(fromId, toId, weight, type);
            addDirectedEdgeIfMissing(toId, fromId, weight, type);
        } catch (NumberFormatException ignored) {
            // Skip malformed rows
        }
    }

    private void addDirectedEdgeIfMissing(String fromId, String toId, double weight, String type) {
        List<Edge> edges = adjacencyList.computeIfAbsent(fromId, k -> new ArrayList<>());
        for (Edge existing : edges) {
            if (existing.toId.equals(toId)) {
                return;
            }
        }
        edges.add(new Edge(fromId, toId, weight, type));
    }

    public List<Station> getAllStations() {
        return new ArrayList<>(stationsById.values());
    }

    public File getLoadedFile() {
        return loadedFile;
    }

    public RouteResult findShortestPath(String startId, String endId) {
        if (!stationsById.containsKey(startId) || !stationsById.containsKey(endId)) {
            return new RouteResult(Collections.emptyList(), Collections.emptyList(), 0.0, 0, 0);
        }
        if (startId.equals(endId)) {
            return new RouteResult(Collections.singletonList(stationsById.get(startId)), Collections.emptyList(), 0.0, 0, 0);
        }

        Map<String, Double> dist = new HashMap<>();
        Map<String, Edge> prevEdge = new HashMap<>();
        Set<String> visited = new HashSet<>();

        for (String id : stationsById.keySet()) {
            dist.put(id, Double.POSITIVE_INFINITY);
        }
        dist.put(startId, 0.0);

        MinHeap pq = new MinHeap();
        pq.insert(startId, 0.0);

        while (!pq.isEmpty()) {
            MinHeap.HeapNode current = pq.extractMin();
            String u = current.stationId;

            if (visited.contains(u)) continue;
            visited.add(u);

            if (u.equals(endId)) break;

            for (Edge edge : adjacencyList.getOrDefault(u, Collections.emptyList())) {
                String v = edge.toId;
                if (visited.contains(v)) continue;

                double candidateCost = dist.get(u) + edge.weightMinutes;
                if (candidateCost < dist.get(v)) {
                    dist.put(v, candidateCost);
                    prevEdge.put(v, edge);
                    pq.insert(v, candidateCost);
                }
            }
        }

        if (!prevEdge.containsKey(endId)) {
            return new RouteResult(Collections.emptyList(), Collections.emptyList(), 0.0, 0, 0);
        }

        LinkedList<Station> path = new LinkedList<>();
        LinkedList<Edge> usedEdges = new LinkedList<>();
        int stops = 0;

        String curr = endId;
        path.addFirst(stationsById.get(curr));
        while (prevEdge.containsKey(curr)) {
            Edge e = prevEdge.get(curr);
            usedEdges.addFirst(e);
            if (!"TRANSFER".equalsIgnoreCase(e.type)) {
                stops++;
            }
            curr = e.fromId;
            path.addFirst(stationsById.get(curr));
        }

        // Count logical line transfers (group consecutive TRANSFER edges via a hub as 1 transfer)
        int logicalTransfers = 0;
        boolean inTransfer = false;
        for (Edge e : usedEdges) {
            if ("TRANSFER".equalsIgnoreCase(e.type)) {
                if (!inTransfer) {
                    logicalTransfers++;
                    inTransfer = true;
                }
            } else {
                inTransfer = false;
            }
        }

        return new RouteResult(path, usedEdges, dist.get(endId), logicalTransfers, stops);
    }
}