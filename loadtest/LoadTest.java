import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Fires booking requests at the SAME instant.
 *
 * Usage (Java 21, no build needed):
 *   java loadtest/LoadTest.java <eventId> <users> [mode] [requestsPerUser]
 *
 *   mode            NAIVE | PESSIMISTIC | OPTIMISTIC | REDIS   (omit = server default)
 *   requestsPerUser 1 (default). Use 2+ to test duplicate-booking protection.
 *
 * Example: java loadtest/LoadTest.java 2 1000 REDIS 2
 */
public class LoadTest {

    public static void main(String[] args) throws Exception {
        long eventId = args.length > 0 ? Long.parseLong(args[0]) : 1;
        int users = args.length > 1 ? Integer.parseInt(args[1]) : 1000;
        String mode = args.length > 2 ? args[2].toUpperCase() : null;
        int perUser = args.length > 3 ? Integer.parseInt(args[3]) : 1;
        String base = "http://localhost:8080";
        String url = base + "/api/events/" + eventId + "/bookings" + (mode != null ? "?mode=" + mode : "");

        HttpClient client = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        AtomicInteger booked = new AtomicInteger();
        AtomicInteger soldOut = new AtomicInteger();
        AtomicInteger duplicate = new AtomicInteger();
        AtomicInteger conflict = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        CountDownLatch startGun = new CountDownLatch(1);

        int total = users * perUser;
        System.out.printf("Firing %d requests (%d users x %d) at event %d, mode=%s...%n",
                total, users, perUser, eventId, mode == null ? "default" : mode);
        long startNanos;

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < users; i++) {
                String body = "{\"userId\":\"user-" + i + "\"}";
                for (int r = 0; r < perUser; r++) {
                    executor.submit(() -> {
                        startGun.await(); // every thread waits here, then all go at once
                        HttpRequest req = HttpRequest.newBuilder()
                                .uri(URI.create(url))
                                .header("Content-Type", "application/json")
                                .timeout(Duration.ofSeconds(120))
                                .POST(HttpRequest.BodyPublishers.ofString(body))
                                .build();
                        try {
                            HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
                            String text = res.body().toLowerCase();
                            if (res.statusCode() == 201) booked.incrementAndGet();
                            else if (res.statusCode() == 409 && text.contains("sold out")) soldOut.incrementAndGet();
                            else if (res.statusCode() == 409 && text.contains("already booked")) duplicate.incrementAndGet();
                            else if (res.statusCode() == 409) conflict.incrementAndGet();
                            else errors.incrementAndGet();
                        } catch (Exception e) {
                            errors.incrementAndGet();
                        }
                        return null;
                    });
                }
            }
            startNanos = System.nanoTime();
            startGun.countDown();
        } // closing the executor waits for every request to finish

        long ms = (System.nanoTime() - startNanos) / 1_000_000;
        System.out.printf("Done in %d ms (%.0f req/s)%n", ms, total * 1000.0 / Math.max(ms, 1));
        System.out.printf("  201 Booked          : %d%n", booked.get());
        System.out.printf("  409 Sold out        : %d%n", soldOut.get());
        System.out.printf("  409 Already booked  : %d%n", duplicate.get());
        System.out.printf("  409 Retry conflict  : %d%n", conflict.get());
        System.out.printf("  Errors              : %d%n", errors.get());

        HttpRequest statsReq = HttpRequest.newBuilder()
                .uri(URI.create(base + "/api/events/" + eventId + "/stats"))
                .GET().build();
        System.out.println("Server stats: " + client.send(statsReq, HttpResponse.BodyHandlers.ofString()).body());
    }
}
