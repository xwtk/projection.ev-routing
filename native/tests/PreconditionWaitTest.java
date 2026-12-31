package epp.ev;

import java.util.concurrent.Executor;

// javac -cp <android.jar> -d out native/ev/Precondition.java native/ev/Mod.java native/tests/PreconditionWaitTest.java
// java -ea -cp out:<android.jar> epp.ev.PreconditionWaitTest
/** the car heats when it chooses: an EV6 took 33 min after the request (Open-HMG/projection-ev-routing#13) */
public final class PreconditionWaitTest {
    static long now = 100000;
    static int indicator;
    static String calls = "";

    public static void main(String[] args) {
        Precondition.Car car = new Precondition.Car() {
            public int ready() { return 1; }
            public int setting() { return 2; }
            public int indicator() { return indicator; }
            public void route(int km) { calls += "km "; }
            public void time(int min) { calls += min + " "; }
            public void station(int a, int b) { calls += "station" + a + b + " "; }
            public long now() { return now; }
            public void pause(long ms) { now += ms; }
        };
        Precondition p = new Precondition(null, car, new Executor() {
            public void execute(Runnable r) { r.run(); }
        });

        p.update(true, 112000, 61 * 60, "aa");
        assert calls.isEmpty() && p.state().equals("waiting") : "asked before 60 min: " + calls;
        p.update(true, 110000, 60 * 60, "aa");
        assert take().equals("km 60 station23 ") : "didn't ask at 60 min";

        for (int min = 59; min >= 24; min--) {
            now += 60000;
            p.update(true, min * 1800, min * 60, "aa");
            assert take().equals("km " + min + " ") : "gave up, or repeated the station event, at " + min + " min";
        }
        indicator = 1;
        now += 3000;
        p.tick();
        assert p.state().equals("active");

        // the car finishes: not asked again for this charger
        indicator = 0;
        now += 3000;
        p.tick();
        assert take().equals("km 1023 station00 ") && p.state().equals("ended");
        p.update(true, 30000, 1000, "aa");
        assert calls.isEmpty();

        // never heats (a warm battery): held to arrival, then cleared
        p.update(false, 5000, 300, "aa");
        p.update(true, 50000, 1800, "aa");
        assert take().endsWith("station23 ");

        // a reroute (0.5 s), then a lost link (59 s): kept alive, not started again
        p.gap("guidance state 0");
        now += 500;
        p.tick();
        p.update(true, 50000, 1800, "carplay");
        assert !calls.contains("station") : "a reroute restarted it: " + calls;
        p.gap("phone disconnected");
        for (int i = 0; i < 19; i++) {
            now += 3000;
            p.tick();
        }
        assert calls.contains("km 30 ") && !calls.contains("station") : "a short gap ended it: " + take();
        p.update(true, 49000, 1740, "carplay");
        take();
        // Google Maps leaves the charger out, and it stays out
        p.update(false, 49000, 1740, "aa");
        assert !calls.contains("station") : "no hold: " + calls;
        now += 60000;
        p.tick();
        assert take().endsWith("km 1023 station00 ") : "held for more than 60 s";
        // the link doesn't come back
        p.update(true, 49000, 1740, "carplay");
        take();
        p.gap("phone disconnected");
        now += 60000;
        p.tick();
        assert take().equals("km 1023 station00 ");
        // a real end, during a gap too, is at once
        p.update(true, 49000, 1740, "carplay");
        p.gap("guidance state 0");
        take();
        p.stop("route guidance stopped");
        assert take().equals("km 1023 station00 ");

        p.update(true, 49000, 1740, "aa");
        take();
        p.update(true, 299, 20, "aa");
        assert take().equals("km 1023 station00 ") && p.state().equals("off");
        System.out.println("ok   waits for the car");
    }

    private static String take() {
        String s = calls;
        calls = "";
        return s;
    }
}
