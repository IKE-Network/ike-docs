/*
 * Copyright © 2026 IKE Network (support@ike.network)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package network.ike.docs.koncept;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Asks a Kroki server to draw a diagram (IKE-Network/ike-issues#1442).
 *
 * <p>The diagram's text is posted to {@code <server>/<type>/<format>}, as the Kroki
 * interface describes, and the answer is the drawing. A server that cannot be reached, or
 * answers with a server error, is asked twice more, a second apart; an answer that names a
 * fault in the diagram is reported at once.
 */
final class KrokiClient {

    private static final int ATTEMPTS = 3;

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private KrokiClient() {
    }

    /**
     * The drawing of a diagram.
     *
     * @param serverUrl the Kroki server, as {@code diagram-server-url} names it
     * @param type      the diagram type, such as {@code plantuml} or {@code graphviz}
     * @param format    the drawing's format, such as {@code svg}
     * @param code      the diagram's text
     * @return the drawing as the server sent it
     * @throws IOException when the server cannot draw it
     */
    static String draw(String serverUrl, String type, String format, String code) throws IOException {
        String base = serverUrl.endsWith("/") ? serverUrl.substring(0, serverUrl.length() - 1) : serverUrl;
        URI uri = URI.create(base + "/" + type + "/" + format);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "text/plain; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(code, StandardCharsets.UTF_8))
                .build();
        IOException last = null;
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                HttpResponse<String> response = HTTP.send(request,
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                int status = response.statusCode();
                if (status == 200) {
                    return response.body();
                }
                String answer = uri + " answered " + status + ": " + brief(response.body());
                if (status < 500) {
                    throw new FaultInDiagram(answer);
                }
                last = new IOException(answer);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new InterruptedIOException("interrupted while " + uri + " was drawing");
            } catch (FaultInDiagram e) {
                throw e;
            } catch (IOException e) {
                last = e;
            }
            if (attempt < ATTEMPTS) {
                pause();
            }
        }
        throw last;
    }

    /** An answer that names a fault in the request, which asking again does not mend. */
    private static final class FaultInDiagram extends IOException {
        FaultInDiagram(String message) {
            super(message);
        }
    }

    private static String brief(String body) {
        String text = body == null ? "" : body.strip();
        return text.length() > 500 ? text.substring(0, 500) + "…" : text;
    }

    private static void pause() throws InterruptedIOException {
        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("interrupted between attempts");
        }
    }
}
