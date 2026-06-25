import java.util.*;
import java.io.*;
import java.security.*;
import java.nio.charset.StandardCharsets;

/**
 * Features: AVL Tree (numeric-ID fix), Auth (HashMap+AVL+Stack), B+ Tree,
 *           BFS, Dijkstra, Merge Sort, Fractional Knapsack, CSV I/O.
 */
public class Agro_Chain1 {

    // ── CropBatch ──────────────────────────────────────────────────────────
    static class CropBatch {
        String batchID, cropType, harvestDate, region;
        double price;
        int quantity;

        CropBatch(String id, String type, double price, int qty, String date, String region) {
            this.batchID = id; this.cropType = type; this.price = price;
            this.quantity = qty; this.harvestDate = date; this.region = region;
        }

        // Numeric suffix fix: "B1" < "B2" < "B10" instead of lexicographic order.
        int numericSuffix() {
            int i = batchID.length() - 1;
            while (i >= 0 && Character.isDigit(batchID.charAt(i))) i--;
            String num = batchID.substring(i + 1);
            try { return num.isEmpty() ? 0 : Integer.parseInt(num); }
            catch (NumberFormatException e) { return 0; }
        }

        int compareByID(CropBatch o) {
            String pa = batchID.replaceAll("\\d+$", "");
            String pb = o.batchID.replaceAll("\\d+$", "");
            int cmp = pa.compareTo(pb);
            return cmp != 0 ? cmp : Integer.compare(numericSuffix(), o.numericSuffix());
        }

        @Override public String toString() {
            return String.format("  %-8s | %-15s | Rs%8.2f | %5d units | %s | %s",
                    batchID, cropType, price, quantity, harvestDate, region);
        }
    }

    // ── User / Role / Session ────────────────────────────────────────────
    enum Role { ADMIN, USER }

    static class User {
        String username, passwordHash, fullName, email;
        Role role;
        User(String u, String h, String fn, String e, Role r) {
            username = u; passwordHash = h; fullName = fn; email = e; role = r;
        }
        @Override public String toString() {
            return String.format("  %-15s | %-8s | %-20s | %s", username, role, fullName, email);
        }
    }

    static class Session {
        User user;
        long loginTimeMs = System.currentTimeMillis();
        Session(User u) { user = u; }
        String loginTime() {
            long s = loginTimeMs / 1000;
            return String.format("%02d:%02d:%02d", (s / 3600) % 24, (s / 60) % 60, s % 60);
        }
    }

    // ── Password hashing (SHA-256) ───────────────────────────────────────
    static class PasswordUtil {
        static String hash(String plain) {
            try {
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                byte[] b = md.digest(plain.getBytes(StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                for (byte x : b) sb.append(String.format("%02x", x));
                return sb.toString();
            } catch (NoSuchAlgorithmException e) { throw new RuntimeException(e); }
        }
        static boolean verify(String plain, String storedHash) { return hash(plain).equals(storedHash); }
    }

    // ── Generic AVL Tree (reused for Users and CropBatches) ─────────────
    static class AVLNode<T> {
        T data;
        AVLNode<T> left, right;
        int height = 1;
        AVLNode(T data) { this.data = data; }
    }

    static class AVLTree<T> {
        AVLNode<T> root;
        final Comparator<T> cmp;
        AVLTree(Comparator<T> cmp) { this.cmp = cmp; }

        int h(AVLNode<T> n) { return n == null ? 0 : n.height; }
        int balance(AVLNode<T> n) { return n == null ? 0 : h(n.left) - h(n.right); }
        void updateH(AVLNode<T> n) { n.height = 1 + Math.max(h(n.left), h(n.right)); }

        AVLNode<T> rotateRight(AVLNode<T> y) {
            AVLNode<T> x = y.left, b = x.right;
            x.right = y; y.left = b;
            updateH(y); updateH(x);
            return x;
        }
        AVLNode<T> rotateLeft(AVLNode<T> x) {
            AVLNode<T> y = x.right, b = y.left;
            y.left = x; x.right = b;
            updateH(x); updateH(y);
            return y;
        }
        AVLNode<T> rebalance(AVLNode<T> n, T key) {
            updateH(n);
            int bal = balance(n);
            if (bal > 1 && cmp.compare(key, n.left.data) < 0) return rotateRight(n);
            if (bal < -1 && cmp.compare(key, n.right.data) > 0) return rotateLeft(n);
            if (bal > 1) { n.left = rotateLeft(n.left); return rotateRight(n); }
            if (bal < -1) { n.right = rotateRight(n.right); return rotateLeft(n); }
            return n;
        }

        AVLNode<T> insert(AVLNode<T> n, T data) {
            if (n == null) return new AVLNode<>(data);
            int c = cmp.compare(data, n.data);
            if (c < 0) n.left = insert(n.left, data);
            else if (c > 0) n.right = insert(n.right, data);
            else { n.data = data; return n; }
            return rebalance(n, data);
        }
        void insert(T data) { root = insert(root, data); }

        T find(T key) {
            AVLNode<T> n = root;
            while (n != null) {
                int c = cmp.compare(key, n.data);
                if (c == 0) return n.data;
                n = c < 0 ? n.left : n.right;
            }
            return null;
        }

        AVLNode<T> minNode(AVLNode<T> n) { while (n.left != null) n = n.left; return n; }
        AVLNode<T> delete(AVLNode<T> n, T key) {
            if (n == null) return null;
            int c = cmp.compare(key, n.data);
            if (c < 0) n.left = delete(n.left, key);
            else if (c > 0) n.right = delete(n.right, key);
            else {
                if (n.left == null) return n.right;
                if (n.right == null) return n.left;
                AVLNode<T> succ = minNode(n.right);
                n.data = succ.data;
                n.right = delete(n.right, succ.data);
            }
            return rebalance(n, n.data);
        }
        void delete(T key) { root = delete(root, key); }

        void inorder(AVLNode<T> n, List<T> out) {
            if (n == null) return;
            inorder(n.left, out); out.add(n.data); inorder(n.right, out);
        }
        List<T> sortedList() { List<T> out = new ArrayList<>(); inorder(root, out); return out; }
    }

    // ── Authentication Manager ──────────────────────────────────────────
    static class AuthManager {
        final HashMap<String, User> userMap = new HashMap<>();
        final AVLTree<User> userTree = new AVLTree<>((a, b) -> a.username.compareTo(b.username));
        final Stack<Session> sessions = new Stack<>();

        AuthManager() {
            User admin = new User("admin", PasswordUtil.hash("admin123"),
                    "System Administrator", "admin@agrochain.com", Role.ADMIN);
            userMap.put("admin", admin);
            userTree.insert(admin);
        }

        boolean signUp(String u, String p, String fn, String e) {
            if (userMap.containsKey(u)) return false;
            User nu = new User(u, PasswordUtil.hash(p), fn, e, Role.USER);
            userMap.put(u, nu);
            userTree.insert(nu);
            return true;
        }

        Session login(String u, String p) {
            User user = userMap.get(u);
            if (user == null || !PasswordUtil.verify(p, user.passwordHash)) return null;
            Session s = new Session(user);
            sessions.push(s);
            return s;
        }

        void logout() { if (!sessions.isEmpty()) sessions.pop(); }
        Session currentSession() { return sessions.isEmpty() ? null : sessions.peek(); }
        User currentUser() { Session s = currentSession(); return s == null ? null : s.user; }
        boolean isLoggedIn() { return !sessions.isEmpty(); }

        List<User> listAllUsers() { return userTree.sortedList(); }

        boolean deleteUser(String u) {
            if (!userMap.containsKey(u) || u.equals("admin")) return false;
            User victim = userMap.remove(u);
            userTree.delete(victim);
            return true;
        }

        boolean promoteToAdmin(String u) {
            User user = userMap.get(u);
            if (user == null || user.role == Role.ADMIN) return false;
            user.role = Role.ADMIN;
            return true;
        }

        int totalUsers() { return userMap.size(); }
    }

    // ── Crop AVL wrapper + B+ Tree (simplified single-leaf range index) ─
    static class CropAVLTree {
        final AVLTree<CropBatch> tree = new AVLTree<>(CropBatch::compareByID);
        void insertCrop(CropBatch b) { tree.insert(b); }
        void deleteCrop(CropBatch b) { tree.delete(b); }
        CropBatch findByID(String id) { return tree.find(new CropBatch(id, "", 0, 0, "", "")); }
        List<CropBatch> getSortedList() { return tree.sortedList(); }
        boolean isEmpty() { return tree.root == null; }
    }

    static class BPlusTree {
        final List<CropBatch> leaf = new ArrayList<>();

        void insert(CropBatch b) {
            leaf.add(b);
            leaf.sort(CropBatch::compareByID);
        }

        // BUG FIX: delete() keeps the leaf in sync with deletions so range
        // queries never return "ghost" batches that were already removed.
        void delete(CropBatch b) { leaf.removeIf(x -> x.compareByID(b) == 0); }

        List<CropBatch> rangeQuery(String startID, String endID) {
            CropBatch lo = new CropBatch(startID, "", 0, 0, "", "");
            CropBatch hi = new CropBatch(endID, "", 0, 0, "", "");
            List<CropBatch> result = new ArrayList<>();
            for (CropBatch b : leaf)
                if (b.compareByID(lo) >= 0 && b.compareByID(hi) <= 0) result.add(b);
            return result;
        }
    }

    // ── Supply Network Graph (BFS) ───────────────────────────────────────
    static class SupplyGraph {
        final Map<String, Map<String, Integer>> adj = new LinkedHashMap<>();

        void addEdge(String u, String v, int cost) {
            adj.computeIfAbsent(u, k -> new LinkedHashMap<>()).put(v, cost);
            adj.computeIfAbsent(v, k -> new LinkedHashMap<>()).put(u, cost);
        }

        List<String> bfs(String start) {
            List<String> path = new ArrayList<>();
            if (!adj.containsKey(start)) { path.add(start + " (node not found in network)"); return path; }
            Set<String> visited = new LinkedHashSet<>(List.of(start));
            Queue<String> q = new LinkedList<>(List.of(start));
            while (!q.isEmpty()) {
                String node = q.poll();
                path.add(node);
                for (String nb : adj.getOrDefault(node, Map.of()).keySet())
                    if (visited.add(nb)) q.add(nb);
            }
            return path;
        }

        Set<String> nodes() { return adj.keySet(); }
    }

    // ── Dijkstra Shortest Path ───────────────────────────────────────────
    record Edge(String to, int weight) {}

    static Map<String, Integer> shortestPaths(Map<String, List<Edge>> graph, String start) {
        Map<String, Integer> dist = new HashMap<>();
        for (String node : graph.keySet()) dist.put(node, Integer.MAX_VALUE);
        if (!graph.containsKey(start)) return dist;
        dist.put(start, 0);
        PriorityQueue<String> pq = new PriorityQueue<>(Comparator.comparingInt(dist::get));
        pq.add(start);
        while (!pq.isEmpty()) {
            String cur = pq.poll();
            int curDist = dist.get(cur);
            if (curDist == Integer.MAX_VALUE) continue;
            for (Edge e : graph.getOrDefault(cur, List.of())) {
                int nd = curDist + e.weight();
                if (nd < dist.getOrDefault(e.to(), Integer.MAX_VALUE)) { dist.put(e.to(), nd); pq.add(e.to()); }
            }
        }
        return dist;
    }

    // ── Merge Sort ────────────────────────────────────────────────────────
    static <T> List<T> mergeSort(List<T> list, Comparator<T> cmp) {
        if (list.size() <= 1) return new ArrayList<>(list);
        int mid = list.size() / 2;
        List<T> l = mergeSort(new ArrayList<>(list.subList(0, mid)), cmp);
        List<T> r = mergeSort(new ArrayList<>(list.subList(mid, list.size())), cmp);
        List<T> out = new ArrayList<>(l.size() + r.size());
        int i = 0, j = 0;
        while (i < l.size() && j < r.size())
            out.add(cmp.compare(l.get(i), r.get(j)) <= 0 ? l.get(i++) : r.get(j++));
        out.addAll(l.subList(i, l.size()));
        out.addAll(r.subList(j, r.size()));
        return out;
    }

    // ── Fractional Knapsack ───────────────────────────────────────────────
    static double maxProfit(List<CropBatch> batches, int capacity) {
        List<CropBatch> sorted = new ArrayList<>(batches);
        sorted.sort((a, b) -> Double.compare(b.price / b.quantity, a.price / a.quantity));
        double profit = 0;
        int remaining = capacity;
        for (CropBatch b : sorted) {
            if (remaining <= 0) break;
            if (b.quantity <= remaining) { profit += b.price; remaining -= b.quantity; }
            else { profit += (double) remaining * b.price / b.quantity; remaining = 0; }
        }
        return profit;
    }

    // ── CSV Import / Export ──────────────────────────────────────────────
    static class CSVManager {
        static final String HEADER = "BatchID,CropType,Price,Quantity,HarvestDate,Region";

        static void exportToCSV(List<CropBatch> batches, String path) {
            try (PrintWriter pw = new PrintWriter(new FileWriter(path))) {
                pw.println(HEADER);
                for (CropBatch b : batches)
                    pw.printf("%s,%s,%.2f,%d,%s,%s%n", esc(b.batchID), esc(b.cropType),
                            b.price, b.quantity, esc(b.harvestDate), esc(b.region));
                System.out.println("  [OK] Exported " + batches.size() + " batch(es) to: " + path);
            } catch (IOException e) { System.out.println("  [ERROR] " + e.getMessage()); }
        }

        static List<CropBatch> importFromCSV(String path) {
            List<CropBatch> list = new ArrayList<>();
            File f = new File(path);
            if (!f.exists()) { System.out.println("  [ERROR] File not found: " + path); return list; }
            try (BufferedReader br = new BufferedReader(new FileReader(f))) {
                br.readLine();
                String line; int ln = 1;
                while ((line = br.readLine()) != null) {
                    ln++; line = line.trim();
                    if (line.isEmpty()) continue;
                    try {
                        String[] f2 = parseLine(line);
                        if (f2.length < 6) { System.out.println("  [SKIP] Line " + ln + " (too few fields)"); continue; }
                        list.add(new CropBatch(f2[0].trim(), f2[1].trim(),
                                Double.parseDouble(f2[2].trim()), Integer.parseInt(f2[3].trim()),
                                f2[4].trim(), f2[5].trim()));
                    } catch (NumberFormatException e) { System.out.println("  [SKIP] Line " + ln + " (bad number)"); }
                }
                System.out.println("  [OK] Imported " + list.size() + " batch(es) from: " + path);
            } catch (IOException e) { System.out.println("  [ERROR] " + e.getMessage()); }
            return list;
        }

        static String[] parseLine(String line) {
            List<String> fields = new ArrayList<>();
            StringBuilder cur = new StringBuilder();
            boolean inQ = false;
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (c == '"') {
                    if (inQ && i + 1 < line.length() && line.charAt(i + 1) == '"') { cur.append('"'); i++; }
                    else inQ = !inQ;
                } else if (c == ',' && !inQ) { fields.add(cur.toString()); cur = new StringBuilder(); }
                else cur.append(c);
            }
            fields.add(cur.toString());
            return fields.toArray(new String[0]);
        }

        static String esc(String s) {
            if (s == null) return "";
            return (s.contains(",") || s.contains("\"") || s.contains("\n"))
                    ? "\"" + s.replace("\"", "\"\"") + "\"" : s;
        }
    }

    // ── UI Helpers ────────────────────────────────────────────────────────
    static class UI {
        static final String LINE = "=".repeat(70), SLINE = "-".repeat(70);
        static final Scanner sc = new Scanner(System.in);

        static void header(String t) {
            int pad = Math.max(0, (70 - t.length()) / 2);
            System.out.println("\n" + LINE + "\n" + " ".repeat(pad) + t + "\n" + LINE);
        }
        static void section(String t) { System.out.println("\n" + SLINE + "\n  " + t + "\n" + SLINE); }
        static void ok(String m) { System.out.println("  [OK] " + m); }
        static void err(String m) { System.out.println("  [ERROR] " + m); }
        static void info(String m) { System.out.println("  [INFO] " + m); }

        static String str(String p) { System.out.print("  " + p); return sc.nextLine().trim(); }
        static int intVal(String p) {
            while (true) {
                System.out.print("  " + p);
                try { return Integer.parseInt(sc.nextLine().trim()); }
                catch (NumberFormatException e) { err("Enter a valid integer."); }
            }
        }
        static double dbl(String p) {
            while (true) {
                System.out.print("  " + p);
                try { return Double.parseDouble(sc.nextLine().trim()); }
                catch (NumberFormatException e) { err("Enter a valid number."); }
            }
        }
        static boolean confirm(String p) {
            String r = str(p + " (yes/no): ");
            return r.equalsIgnoreCase("yes") || r.equalsIgnoreCase("y");
        }
        static CropBatch readCropBatch() {
            String id = str("Batch ID          : ");
            String type = str("Crop Type         : ");
            double price = dbl("Price per unit (Rs): ");
            int qty = intVal("Quantity          : ");
            String date = str("Harvest Date (YYYY-MM-DD): ");
            String reg = str("Region            : ");
            return new CropBatch(id, type, price, qty, date, reg);
        }
    }

    // ── Shared application state ─────────────────────────────────────────
    static AuthManager auth = new AuthManager();
    static CropAVLTree avlTree = new CropAVLTree();
    static BPlusTree bPlusTree = new BPlusTree();
    static SupplyGraph supplyGraph;
    static Map<String, List<Edge>> deliveryGraph;

    public static void main(String[] args) {
        buildNetworks();
        UI.header("AgroChain - Agriculture Supply Chain System");
        System.out.println("  Default Admin -> username: admin  |  password: admin123");
        showMainMenu();
    }

    static void buildNetworks() {
        supplyGraph = new SupplyGraph();
        supplyGraph.addEdge("Farm_A", "Warehouse_1", 10);
        supplyGraph.addEdge("Farm_A", "Warehouse_2", 15);
        supplyGraph.addEdge("Warehouse_1", "Market_X", 20);
        supplyGraph.addEdge("Warehouse_2", "Market_Y", 25);
        supplyGraph.addEdge("Warehouse_1", "Market_Y", 35);

        deliveryGraph = new LinkedHashMap<>();
        deliveryGraph.put("Farm", List.of(new Edge("WH1", 10), new Edge("WH2", 15)));
        deliveryGraph.put("WH1", List.of(new Edge("Market1", 20), new Edge("Market2", 30)));
        deliveryGraph.put("WH2", List.of(new Edge("Market1", 25), new Edge("Market2", 18)));
        deliveryGraph.put("Market1", List.of());
        deliveryGraph.put("Market2", List.of());
    }

    // ── Main / Login / Signup ────────────────────────────────────────────
    static void showMainMenu() {
        while (true) {
            UI.header("MAIN MENU");
            System.out.println("  1. Login\n  2. Sign Up\n  3. Exit");
            switch (UI.intVal("Enter choice: ")) {
                case 1 -> doLogin();
                case 2 -> doSignUp();
                case 3 -> { UI.ok("Goodbye!"); return; }
                default -> UI.err("Invalid choice.");
            }
        }
    }

    static void doLogin() {
        UI.section("LOGIN");
        Session s = auth.login(UI.str("Username : "), UI.str("Password : "));
        if (s == null) { UI.err("Invalid username or password."); return; }
        UI.ok("Welcome, " + s.user.fullName + "!  [" + s.user.role + "]  Login time: " + s.loginTime());
        if (s.user.role == Role.ADMIN) adminMenu(); else userMenu();
    }

    static void doSignUp() {
        UI.section("SIGN UP");
        String u = UI.str("Choose username : ");
        String p = UI.str("Choose password : ");
        String fn = UI.str("Full name       : ");
        String e = UI.str("Email           : ");
        if (auth.signUp(u, p, fn, e)) UI.ok("Account created! You can now log in.");
        else UI.err("Username '" + u + "' is already taken.");
    }

    // ── User / Admin Menus ────────────────────────────────────────────────
    static void userMenu() {
        String[] items = {"View Inventory (AVL Tree - sorted)", "Add Crop Batch", "B+ Tree Range Query",
                "Supply Network BFS", "Shortest Delivery Path (Dijkstra)", "Sort Batches",
                "Knapsack Profit Optimizer", "Export Inventory to CSV", "Import Inventory from CSV", "Logout"};
        while (auth.isLoggedIn()) {
            UI.header("USER MENU  [" + auth.currentUser().username + "]");
            for (int i = 0; i < items.length; i++) System.out.printf("  %-3d %s%n", i + 1, items[i]);
            int c = UI.intVal("Enter choice: ");
            switch (c) {
                case 1 -> viewInventory();
                case 2 -> addCrop();
                case 3 -> rangeQuery();
                case 4 -> bfsNetwork();
                case 5 -> dijkstraRoutes();
                case 6 -> sortMenu();
                case 7 -> knapsackMenu();
                case 8 -> exportCSV();
                case 9 -> importCSV();
                case 10 -> { auth.logout(); UI.ok("Logged out."); return; }
                default -> UI.err("Invalid choice.");
            }
        }
    }

    static void adminMenu() {
        String[] items = {"View Inventory (AVL Tree - sorted)", "Add Crop Batch", "Edit Crop Batch",
                "Delete Crop Batch", "B+ Tree Range Query", "Supply Network BFS",
                "Shortest Delivery Path (Dijkstra)", "Sort Batches", "Knapsack Profit Optimizer",
                "Export Inventory to CSV", "Import Inventory from CSV", "List All Users (AVL sorted)",
                "Delete User", "Promote User to Admin", "Logout"};
        while (auth.isLoggedIn()) {
            UI.header("ADMIN MENU  [" + auth.currentUser().username + "]");
            for (int i = 0; i < items.length; i++) System.out.printf("  %-3d %s%n", i + 1, items[i]);
            int c = UI.intVal("Enter choice: ");
            switch (c) {
                case 1 -> viewInventory();
                case 2 -> addCrop();
                case 3 -> editCrop();
                case 4 -> deleteCrop();
                case 5 -> rangeQuery();
                case 6 -> bfsNetwork();
                case 7 -> dijkstraRoutes();
                case 8 -> sortMenu();
                case 9 -> knapsackMenu();
                case 10 -> exportCSV();
                case 11 -> importCSV();
                case 12 -> listUsers();
                case 13 -> deleteUser();
                case 14 -> promoteUser();
                case 15 -> { auth.logout(); UI.ok("Logged out."); return; }
                default -> UI.err("Invalid choice.");
            }
        }
    }

    // ── Feature implementations ──────────────────────────────────────────
    static void viewInventory() {
        UI.section("AVL TREE -- Sorted Inventory (correct numeric ID order)");
        List<CropBatch> inv = avlTree.getSortedList();
        if (inv.isEmpty()) { UI.info("Inventory is empty."); return; }
        System.out.printf("  %-8s | %-15s | %10s | %11s | %-12s | %s%n", "ID", "Crop", "Price (Rs)", "Quantity", "Harvest", "Region");
        System.out.println("  " + "-".repeat(75));
        inv.forEach(System.out::println);
        UI.info("Total batches: " + inv.size());
    }

    static void addCrop() {
        UI.section("ADD CROP BATCH");
        CropBatch b = UI.readCropBatch();
        if (avlTree.findByID(b.batchID) != null) { UI.err("Batch ID '" + b.batchID + "' already exists. Use Edit to update."); return; }
        avlTree.insertCrop(b);
        bPlusTree.insert(b);
        UI.ok("Batch '" + b.batchID + "' added successfully.");
    }

    static void editCrop() {
        UI.section("EDIT CROP BATCH  [Admin]");
        String id = UI.str("Enter Batch ID to edit: ");
        CropBatch b = avlTree.findByID(id);
        if (b == null) { UI.err("Batch ID '" + id + "' not found."); return; }
        System.out.println("  Current: " + b + "\n  (Press Enter to keep existing value)");

        String type = UI.str("New Crop Type [" + b.cropType + "]: ");
        String priceS = UI.str("New Price     [" + b.price + "]: ");
        String qtyS = UI.str("New Quantity  [" + b.quantity + "]: ");
        String date = UI.str("New Date      [" + b.harvestDate + "]: ");
        String reg = UI.str("New Region    [" + b.region + "]: ");

        if (!type.isEmpty()) b.cropType = type;
        if (!priceS.isEmpty()) try { b.price = Double.parseDouble(priceS); } catch (NumberFormatException e) { UI.err("Bad price, kept original."); }
        if (!qtyS.isEmpty()) try { b.quantity = Integer.parseInt(qtyS); } catch (NumberFormatException e) { UI.err("Bad quantity, kept original."); }
        if (!date.isEmpty()) b.harvestDate = date;
        if (!reg.isEmpty()) b.region = reg;

        avlTree.deleteCrop(b);
        avlTree.insertCrop(b);
        UI.ok("Batch '" + id + "' updated.");
    }

    static void deleteCrop() {
        UI.section("DELETE CROP BATCH  [Admin]");
        String id = UI.str("Enter Batch ID to delete: ");
        CropBatch b = avlTree.findByID(id);
        if (b == null) { UI.err("Batch ID '" + id + "' not found."); return; }
        System.out.println("  Found: " + b);
        if (UI.confirm("Confirm delete?")) {
            avlTree.deleteCrop(b);
            bPlusTree.delete(b); // keep B+ Tree in sync -- fixes ghost results in range queries
            UI.ok("Batch '" + id + "' deleted.");
        } else UI.info("Delete cancelled.");
    }

    static void rangeQuery() {
        UI.section("B+ TREE -- Range Query");
        List<CropBatch> all = avlTree.getSortedList();
        if (all.isEmpty()) { UI.info("Inventory is empty. Add some batches first."); return; }
        StringBuilder ids = new StringBuilder();
        for (CropBatch b : all) ids.append(b.batchID).append(" ");
        UI.info("Available Batch IDs: " + ids.toString().trim());
        String start = UI.str("Start Batch ID: ");
        String end = UI.str("End   Batch ID: ");
        List<CropBatch> results = bPlusTree.rangeQuery(start, end);
        if (results.isEmpty()) UI.info("No batches found in range [" + start + ", " + end + "].");
        else {
            System.out.println("  Results for range [" + start + " -> " + end + "]:");
            results.forEach(System.out::println);
            UI.info("Found: " + results.size() + " batch(es).");
        }
    }

    static void bfsNetwork() {
        UI.section("GRAPH BFS -- Supply Network");
        System.out.println("  Network nodes: " + supplyGraph.nodes());
        String start = UI.str("Start node    : ");
        List<String> path = supplyGraph.bfs(start);
        System.out.println("  BFS traversal from '" + start + "':");
        for (int i = 0; i < path.size(); i++) System.out.println("    Step " + (i + 1) + ": " + path.get(i));
    }

    static void dijkstraRoutes() {
        UI.section("DIJKSTRA -- Shortest Delivery Paths from Farm");
        Map<String, Integer> dist = shortestPaths(deliveryGraph, "Farm");
        System.out.println("  Node           Distance from Farm\n  " + "-".repeat(40));
        dist.entrySet().stream().sorted(Map.Entry.comparingByValue())
                .forEach(e -> System.out.printf("  %-15s %s%n", e.getKey(),
                        e.getValue() == Integer.MAX_VALUE ? "unreachable" : e.getValue() + " units"));
    }

    static void sortMenu() {
        UI.section("MERGE SORT -- Choose Sort Key");
        System.out.println("  1. Price (asc)\n  2. Quantity (asc)\n  3. Crop Type (A->Z)\n  4. Price (desc)");
        int c = UI.intVal("Choice: ");
        List<CropBatch> list = avlTree.getSortedList();
        if (list.isEmpty()) { UI.info("Inventory is empty."); return; }
        Comparator<CropBatch> cmp = switch (c) {
            case 1 -> Comparator.comparingDouble(b -> b.price);
            case 2 -> Comparator.comparingInt(b -> b.quantity);
            case 3 -> Comparator.comparing(b -> b.cropType);
            case 4 -> Comparator.<CropBatch>comparingDouble(b -> b.price).reversed();
            default -> { UI.err("Invalid."); yield Comparator.comparingDouble(b -> b.price); }
        };
        System.out.println("  Sorted result:");
        mergeSort(list, cmp).forEach(System.out::println);
    }

    static void knapsackMenu() {
        UI.section("FRACTIONAL KNAPSACK -- Profit Optimizer");
        List<CropBatch> inv = avlTree.getSortedList();
        if (inv.isEmpty()) { UI.info("Inventory is empty."); return; }
        int cap = UI.intVal("Enter truck capacity (units): ");
        System.out.printf("  Maximum profit with %d unit capacity: Rs%.2f%n", cap, maxProfit(inv, cap));
    }

    static void exportCSV() {
        UI.section("EXPORT TO CSV");
        List<CropBatch> inv = avlTree.getSortedList();
        if (inv.isEmpty()) { UI.info("Nothing to export."); return; }
        CSVManager.exportToCSV(inv, UI.str("Export file path (e.g. crops_export.csv): "));
    }

    static void importCSV() {
        UI.section("IMPORT FROM CSV");
        List<CropBatch> imported = CSVManager.importFromCSV(UI.str("CSV file path: "));
        int added = 0;
        for (CropBatch b : imported) {
            if (avlTree.findByID(b.batchID) == null) { avlTree.insertCrop(b); bPlusTree.insert(b); added++; }
            else UI.info("Skipped duplicate: " + b.batchID);
        }
        UI.ok("Added " + added + " new batch(es) from CSV.");
    }

    static void listUsers() {
        UI.section("USER LIST  [Admin - AVL sorted by username]");
        List<User> users = auth.listAllUsers();
        System.out.printf("  %-15s | %-8s | %-20s | %s%n", "Username", "Role", "Full Name", "Email");
        System.out.println("  " + "-".repeat(65));
        users.forEach(System.out::println);
        UI.info("Total accounts: " + auth.totalUsers());
    }

    static void deleteUser() {
        UI.section("DELETE USER  [Admin]");
        String u = UI.str("Username to delete: ");
        if (u.equals(auth.currentUser().username)) { UI.err("Cannot delete yourself."); return; }
        if (UI.confirm("Delete user '" + u + "'?")) {
            if (auth.deleteUser(u)) UI.ok("User '" + u + "' deleted.");
            else UI.err("User not found or protected.");
        }
    }

    static void promoteUser() {
        UI.section("PROMOTE TO ADMIN  [Admin]");
        String u = UI.str("Username to promote: ");
        if (auth.promoteToAdmin(u)) UI.ok("'" + u + "' is now ADMIN.");
        else UI.err("User not found or already ADMIN.");
    }
}