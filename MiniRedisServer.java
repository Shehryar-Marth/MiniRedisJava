import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Educational, loopback-only TCP key-value server. Requires Java 21. */
public class MiniRedisServer {
    private static final int MAX_LINE = 64 * 1024;
    private static final int MAX_CLIENTS = 1000;
    private static final int IDLE_TIMEOUT_MS = 300_000;
    private final ConcurrentHashMap<String, String> store = new ConcurrentHashMap<>();
    private final AtomicInteger clients = new AtomicInteger();
    private volatile ServerSocket server;

    public void serve(int port) throws IOException {
        try (ServerSocket ss = new ServerSocket(port, 50, InetAddress.getByName("127.0.0.1"))) {
            server = ss;
            System.out.println("MiniRedis listening on 127.0.0.1:" + ss.getLocalPort());
            while (!ss.isClosed()) {
                Socket client;
                try {
                    client = ss.accept();
                } catch (SocketException e) {
                    if (ss.isClosed()) break;
                    throw e;
                }
                if (clients.incrementAndGet() > MAX_CLIENTS) {
                    clients.decrementAndGet();
                    try (client) {
                        client.getOutputStream().write("ERR too many clients\n".getBytes(StandardCharsets.UTF_8));
                    } catch (IOException ignored) { }
                    continue;
                }
                Thread.startVirtualThread(() -> handle(client));
            }
        }
    }

    public void stop() {
        try {
            ServerSocket ss = server;
            if (ss != null) ss.close();
        } catch (IOException ignored) { }
    }

    private void handle(Socket socket) {
        try (socket;
             Reader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             Writer out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
            socket.setSoTimeout(IDLE_TIMEOUT_MS);
            String line;
            while ((line = readLine(in)) != null) {
                String response = execute(line);
                out.write(response + "\n");
                out.flush();
                if (response.equals("BYE") && line.trim().equalsIgnoreCase("QUIT")) break;
            }
        } catch (SocketTimeoutException ignored) {
            // Disconnect idle clients.
        } catch (IOException e) {
            System.err.println("Client connection ended: " + e.getMessage());
        } finally {
            clients.decrementAndGet();
        }
    }

    private static String readLine(Reader in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') return sb.toString();
            if (sb.length() >= MAX_LINE) throw new IOException("line too long");
            sb.append((char) c);
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    String execute(String line) {
        if (line.isBlank()) return "ERR empty command";
        String[] p = line.trim().split("\\s+", 3);
        String cmd = p[0].toUpperCase(Locale.ROOT);
        try {
            return switch (cmd) {
                case "PING" -> p.length == 1 ? "PONG" : "ERR usage: PING";
                case "SET" -> {
                    if (p.length != 3) yield "ERR usage: SET key value";
                    store.put(p[1], p[2]);
                    yield "OK";
                }
                case "GET" -> {
                    if (p.length != 2) yield "ERR usage: GET key";
                    String value = store.get(p[1]);
                    yield value == null ? "(nil)" : value;
                }
                case "DEL" -> p.length != 2 ? "ERR usage: DEL key" : (store.remove(p[1]) == null ? "0" : "1");
                case "EXISTS" -> p.length != 2 ? "ERR usage: EXISTS key" : (store.containsKey(p[1]) ? "1" : "0");
                case "INCR" -> p.length != 2 ? "ERR usage: INCR key" : addTo(p[1], 1);
                case "DECR" -> p.length != 2 ? "ERR usage: DECR key" : addTo(p[1], -1);
                case "DBSIZE" -> p.length == 1 ? Integer.toString(store.size()) : "ERR usage: DBSIZE";
                case "QUIT" -> p.length == 1 ? "BYE" : "ERR usage: QUIT";
                default -> "ERR unknown command";
            };
        } catch (NumberFormatException | ArithmeticException e) {
            return "ERR value is not an integer or out of range";
        }
    }

    private String addTo(String key, long delta) {
        return store.compute(key, (k, current) -> {
            long n = current == null ? 0 : Long.parseLong(current);
            return Long.toString(Math.addExact(n, delta));
        });
    }

    public static void main(String[] args) throws IOException {
        String setting = System.getenv("MINIREDIS_PORT");
        int port = 6380;
        if (setting != null) {
            try {
                port = Integer.parseInt(setting);
                if (port < 1 || port > 65535) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                System.err.println("Invalid MINIREDIS_PORT (expected 1-65535)");
                System.exit(1);
            }
        }
        MiniRedisServer s = new MiniRedisServer();
        Runtime.getRuntime().addShutdownHook(new Thread(s::stop));
        s.serve(port);
    }
}
