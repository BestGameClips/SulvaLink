package net.sulvania.link;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/** Client HTTP vers l'API du bot Discord (POST JSON + en-tête x-api-key). */
public final class Api {
    private final SulvaLink plugin;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public Api(SulvaLink plugin) {
        this.plugin = plugin;
    }

    private HttpRequest build(String path, JsonObject body, int timeoutSeconds) {
        String base = plugin.getConfig().getString("api.url", "http://127.0.0.1:3000").replaceAll("/+$", "");
        String secret = plugin.getConfig().getString("api.secret", "");
        return HttpRequest.newBuilder(URI.create(base + path))
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("Content-Type", "application/json")
                .header("x-api-key", secret)
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
    }

    private static JsonObject parse(HttpResponse<String> response) {
        JsonObject out;
        try {
            out = JsonParser.parseString(response.body()).getAsJsonObject();
        } catch (Exception e) {
            out = new JsonObject();
            out.addProperty("ok", false);
        }
        out.addProperty("_status", response.statusCode());
        return out;
    }

    private static JsonObject failure(Throwable t) {
        JsonObject out = new JsonObject();
        out.addProperty("ok", false);
        out.addProperty("_status", 0);
        out.addProperty("_error", String.valueOf(t.getMessage()));
        return out;
    }

    /** Envoi asynchrone. Le résultat contient toujours "ok" et "_status" (0 = bot injoignable). */
    public CompletableFuture<JsonObject> post(String path, JsonObject body) {
        int timeout = plugin.getConfig().getInt("api.timeout-seconds", 8);
        try {
            return http.sendAsync(build(path, body, timeout), HttpResponse.BodyHandlers.ofString())
                    .thenApply(Api::parse)
                    .exceptionally(Api::failure);
        } catch (Exception e) {
            return CompletableFuture.completedFuture(failure(e));
        }
    }

    /** Envoi bloquant (utilisé uniquement à l'arrêt du serveur). */
    public JsonObject postBlocking(String path, JsonObject body, int timeoutSeconds) {
        try {
            return parse(http.send(build(path, body, timeoutSeconds), HttpResponse.BodyHandlers.ofString()));
        } catch (Exception e) {
            return failure(e);
        }
    }
}
