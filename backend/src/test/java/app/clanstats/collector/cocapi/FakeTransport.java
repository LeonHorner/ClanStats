package app.clanstats.collector.cocapi;

import app.clanstats.Fixtures;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/** Returns programmed responses and records the requests it received. */
final class FakeTransport implements HttpTransport {

    record Request(URI uri, Map<String, String> headers) {}

    private interface Answer {
        RawResponse answer() throws IOException;
    }

    private final Deque<Answer> answers = new ArrayDeque<>();
    private final List<Request> requests = new ArrayList<>();

    FakeTransport respond(int status, String body, Map<String, String> headers) {
        answers.add(() -> new RawResponse(status, headers, body));
        return this;
    }

    FakeTransport respond(int status, String body) {
        return respond(status, body, Map.of());
    }

    FakeTransport respondWithFixture(int status, String fixture) {
        return respond(status, fixture(fixture));
    }

    FakeTransport fail(IOException exception) {
        answers.add(() -> {
            throw exception;
        });
        return this;
    }

    List<Request> requests() {
        return requests;
    }

    @Override
    public RawResponse get(URI uri, Map<String, String> headers) throws IOException {
        requests.add(new Request(uri, headers));
        return answers.remove().answer();
    }

    static String fixture(String name) {
        return Fixtures.read(name);
    }
}
