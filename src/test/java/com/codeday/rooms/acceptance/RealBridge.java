package com.codeday.rooms.acceptance;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * Runs the acceptance tests against the real HTTP API. The token is "idNumber|email";
 * every call sends it as the X-User-Id and X-User-Email headers.
 * An error body whose "error" is not one of the agreed codes (for example a route that does not
 * exist yet) comes back as "HTTP_<status>", so a missing endpoint can never pass a test by accident.
 */
public class RealBridge implements Bridge {

    private static final Set<String> KNOWN_CODES = Set.of(
            ErrorCodes.UNAUTHENTICATED, ErrorCodes.FORBIDDEN, ErrorCodes.INVALID, ErrorCodes.NOT_FOUND,
            ErrorCodes.DUPLICATE, ErrorCodes.CAPACITY, ErrorCodes.NOT_AVAILABLE, ErrorCodes.OVERLAP,
            ErrorCodes.ALREADY_CANCELLED);
    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {
    };
    private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST = new ParameterizedTypeReference<>() {
    };

    private final RestClient http;

    public RealBridge(String baseUrl) {
        this.http = RestClient.builder().baseUrl(baseUrl + "/api").build();
    }

    @Override
    public void reset() {
        Result<Void> r = call(HttpMethod.POST, "/test/reset", null, null, res -> null);
        if (!r.ok()) {
            throw new IllegalStateException("reset failed: " + r.errorCode());
        }
    }

    @Override
    public Result<String> login(String idNumber, String email) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("idNumber", idNumber);
        body.put("email", email);
        return call(HttpMethod.POST, "/login", null, body, res -> idNumber + "|" + email);
    }

    @Override
    public Result<String> addRoom(String token, int building, int room, int capacity) {
        return call(HttpMethod.POST, "/admin/rooms", token,
                Map.of("building", building, "number", room, "capacity", capacity),
                res -> building + "-" + room);
    }

    @Override
    public Result<Void> setAvailability(String token, int building, int room,
                                        LocalDate date, LocalTime from, LocalTime to) {
        return call(HttpMethod.POST, "/admin/rooms/" + building + "/" + room + "/availability", token,
                range(date, from, to), res -> null);
    }

    @Override
    public Result<List<RoomRef>> findFreeRooms(String token, LocalDate date,
                                               LocalTime from, LocalTime to, int participants) {
        String uri = "/rooms/available?date=" + date + "&from=" + from + "&to=" + to
                + "&participants=" + participants;
        return callList(HttpMethod.GET, uri, token, null, rows -> rows.stream()
                .map(r -> new RoomRef(intOf(r.get("building")), intOf(r.get("number")), intOf(r.get("capacity"))))
                .toList());
    }

    @Override
    public Result<String> book(String token, int building, int room, LocalDate date,
                               LocalTime from, LocalTime to, int participants) {
        Map<String, Object> body = new LinkedHashMap<>(range(date, from, to));
        body.put("building", building);
        body.put("number", room);
        body.put("participants", participants);
        return callMap(HttpMethod.POST, "/bookings", token, body, res -> String.valueOf(res.get("id")));
    }

    @Override
    public Result<List<BookingView>> myBookings(String token) {
        return callList(HttpMethod.GET, "/bookings/mine", token, null, rows -> rows.stream()
                .map(r -> new BookingView(String.valueOf(r.get("id")), intOf(r.get("building")),
                        intOf(r.get("number")), LocalDate.parse(String.valueOf(r.get("date"))),
                        LocalTime.parse(String.valueOf(r.get("from"))), LocalTime.parse(String.valueOf(r.get("to"))),
                        intOf(r.get("participants")), String.valueOf(r.get("status"))))
                .toList());
    }

    @Override
    public Result<Void> cancel(String token, String bookingId) {
        return call(HttpMethod.DELETE, "/bookings/" + bookingId, token, null, res -> null);
    }

    @Override
    public Result<Void> joinWaitlist(String token, int building, int room,
                                     LocalDate date, LocalTime from, LocalTime to) {
        Map<String, Object> body = new LinkedHashMap<>(range(date, from, to));
        body.put("building", building);
        body.put("number", room);
        return call(HttpMethod.POST, "/waitlist", token, body, res -> null);
    }

    @Override
    public Result<List<String>> notifications(String token) {
        return callList(HttpMethod.GET, "/notifications", token, null, rows -> rows.stream()
                .map(r -> String.valueOf(r.getOrDefault("message", r.toString())))
                .toList());
    }

    // ---------------------------------------------------------------- plumbing

    private static Map<String, Object> range(LocalDate date, LocalTime from, LocalTime to) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("date", date.toString());
        m.put("from", from.toString());
        m.put("to", to.toString());
        return m;
    }

    private static int intOf(Object o) {
        return ((Number) o).intValue();
    }

    private <T> Result<T> callMap(HttpMethod method, String uri, String token, Object body,
                                  Function<Map<String, Object>, T> onOk) {
        return exchange(method, uri, token, body, MAP, onOk);
    }

    private <T> Result<T> callList(HttpMethod method, String uri, String token, Object body,
                                   Function<List<Map<String, Object>>, T> onOk) {
        return exchange(method, uri, token, body, LIST, onOk);
    }

    private <T> Result<T> call(HttpMethod method, String uri, String token, Object body,
                               Function<Object, T> onOk) {
        return exchange(method, uri, token, body, null, onOk);
    }

    private <B, T> Result<T> exchange(HttpMethod method, String uri, String token, Object body,
                                      ParameterizedTypeReference<B> type, Function<B, T> onOk) {
        RestClient.RequestBodySpec spec = http.method(method).uri(uri);
        if (token != null) {
            int bar = token.indexOf('|');
            spec.header("X-User-Id", bar < 0 ? token : token.substring(0, bar));
            spec.header("X-User-Email", bar < 0 ? "" : token.substring(bar + 1));
        }
        if (body != null) {
            spec.contentType(MediaType.APPLICATION_JSON).body(body);
        }
        return spec.exchange((req, res) -> {
            if (res.getStatusCode().is2xxSuccessful()) {
                B parsed = type == null ? null : res.bodyTo(type);
                return Result.success(onOk.apply(parsed));
            }
            String code = "HTTP_" + res.getStatusCode().value();
            try {
                Map<String, Object> err = res.bodyTo(MAP);
                if (err != null && KNOWN_CODES.contains(String.valueOf(err.get("error")))) {
                    code = String.valueOf(err.get("error"));
                }
            } catch (RuntimeException ignored) {
                // non-JSON error body: keep HTTP_<status>
            }
            return Result.failure(code);
        });
    }
}
