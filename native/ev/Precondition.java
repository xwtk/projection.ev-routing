package epp.ev;

import java.lang.reflect.Method;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

/**
 * Automatic battery preconditioning, the car's side: when a phone's navigation is routing to a DC fast charger as the next
 * stop, tell the car "routed to a charging station, X km, Y min away", as its own navigation does, so the battery
 * management warms the pack for the charge. Shared by the two phones (CarPlay: Ev.noti; Android Auto next).
 *
 * The values are HMG-API's conditioning (Commands.conditioning, Hub): the HEV service takes the route distance (km), the
 * remaining time (min) and then the station event "2, 3" once; the distance and time alone repeat every 5 s while it runs
 * (the station event is the start, and repeating it kept the car from starting). Unreadable values never block a start.
 * Asks from 60 min away. The car then picks when to heat, which can be over half an hour later, so an indicator that stays
 * off is not a refusal.
 * Stops: within 300 m of the charger, guidance ended, Android Auto or the process ending, or the car ended it. A gap (a
 * reroute, the next stop not a charger, CarPlay's link lost) stops it only after HOLD_MS.
 */
public final class Precondition {
    /** what the car lets this read and write; ReflectCar on the head unit, a fake in the test */
    interface Car {
        /** 1 READY, other: not ready, -1 unreadable */
        int ready();

        /** the owner's Battery Conditioning setting: 2 on, 1 off, -1 unreadable */
        int setting();

        /** the conditioning indicator: 1 conditioning, 0 not, -1 unreadable */
        int indicator();

        void route(int km);

        void time(int min);

        void station(int a, int b);

        long now();

        void pause(long ms);
    }

    static final int KM_MAX = 2046, MIN_MAX = 1022, KM_OFF = 2047, MIN_OFF = 1023;
    static final int READY = 1, SETTING_ON = 2;
    static final int ARRIVED_M = 300;
    /** the furthest a start is known to work: the station event goes once, so not before */
    static final int START_MIN = 60;
    static final long KEEP_MS = 5000, STALE_MS = 10 * 60000, TICK_MS = 3000;
    /** Apple Maps says "not active" for half a second in every reroute, and a lost wireless link is usually back in 10-20 s */
    static final long HOLD_MS = 60000;
    static final String TAG = "CarPlayEV precondition: ";

    private final Car car;
    private final Mod mod;
    private final Executor io;
    private ScheduledExecutorService timer;

    // what the phone says (update), and what has been done (the car)
    private boolean wanted;
    private int km, min;
    private long heardAt;
    private String source = "";
    private boolean active;
    private boolean arrivalClearPending;   // a newer request cannot cancel the old route's clear
    private long startedAt, keptAt;
    private long goneAt;           // when wanted went off; the hold runs from it
    private boolean lit;           // the car's indicator has been on since the start
    private boolean blocked;       // ended by the car: no retry until the next charger stop
    private String refused = "";   // the last start refusal logged
    private String state = "off";

    Precondition(Mod mod, Car car, Executor io) {
        this.mod = mod;
        this.car = car;
        this.io = io;
    }

    /** on the head unit: the car's services by reflection, the car's work on one thread of its own */
    static Precondition create(Mod mod) {
        Executor io = new Executor() {
            private ScheduledExecutorService one;

            public synchronized void execute(Runnable r) {
                if (one == null) one = Executors.newSingleThreadScheduledExecutor(new Daemon("CarPlayEV-precondition"));
                one.execute(r);
            }
        };
        return new Precondition(mod, new ReflectCar(), io);
    }

    private static final class Daemon implements ThreadFactory {
        private final String name;

        Daemon(String name) {
            this.name = name;
        }

        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, name);
            t.setDaemon(true);
            return t;
        }
    }

    /**
     * Every navigation update: whether the next stop is a DC charger, and the distance and time to it. Not for an update
     * with no distance yet (meters and seconds below 0 keep the last).
     */
    public void update(boolean dcChargerNext, int metersToStop, int secondsToStop, String from) {
        synchronized (this) {
            heardAt = car.now();
            source = from == null ? "" : from;
            boolean arrived = dcChargerNext && metersToStop >= 0 && metersToStop < ARRIVED_M;
            boolean charger = dcChargerNext && !arrived;
            if (charger) {
                if (metersToStop >= 0) km = clamp((metersToStop + 999) / 1000, KM_MAX);
                if (secondsToStop >= 0) min = clamp((secondsToStop + 59) / 60, MIN_MAX);
            }
            if (!dcChargerNext) blocked = false;   // a new charger stop may try again
            boolean clearOnArrival = arrived && active;
            if (charger != wanted || clearOnArrival) {
                if (clearOnArrival) arrivalClearPending = true;
                wanted = charger;
                goneAt = dcChargerNext ? heardAt - HOLD_MS : heardAt;   // arrived: no hold
                log(charger ? "next stop is a DC charger (" + km + " km, " + min + " min, " + source + ")"
                        : arrived ? "within " + ARRIVED_M + " m of the charger" : "next stop is not a DC charger");
            } else if (!wanted) return;
        }
        io.execute(new Runnable() {
            public void run() {
                reconcile();
            }
        });
        ensureTimer();
    }

    /** guidance ended, Android Auto left, the process is ending: at once */
    public void stop(String why) {
        synchronized (this) {
            if (!wanted && !active) return;
            wanted = false;
            blocked = false;
            goneAt = car.now() - HOLD_MS;
            log("stop wanted: " + why);
        }
        io.execute(new Runnable() {
            public void run() {
                reconcile();
            }
        });
    }

    /** the phone may be right back: the car's request goes on for HOLD_MS */
    public synchronized void gap(String why) {
        if (!wanted) return;
        wanted = false;
        blocked = false;
        goneAt = car.now();
        log("gap: " + why);
    }

    /** the state for the EPP app: off, waiting, requested, active, ended (what the car did last) */
    public synchronized String state() {
        return state;
    }

    /** every few seconds while a route is wanted or running: the keep-alive, the activation watch, the stale guard */
    public void tick() {
        io.execute(new Runnable() {
            public void run() {
                reconcile();
            }
        });
    }

    void ensureTimer() {
        synchronized (this) {
            if (timer != null || mod == null) return;   // the test drives tick() itself
            timer = Executors.newSingleThreadScheduledExecutor(new Daemon("CarPlayEV-precondition-tick"));
            timer.scheduleWithFixedDelay(new Runnable() {
                public void run() {
                    tick();
                }
            }, TICK_MS, TICK_MS, TimeUnit.MILLISECONDS);
        }
    }

    /** ends the timer: a new update starts it again */
    public synchronized void close() {
        if (timer != null) timer.shutdownNow();
        timer = null;
    }

    /** the one place the car is touched; serialised on io */
    synchronized void reconcile() {
        try {
            long now = car.now();
            if (active && now - heardAt >= STALE_MS) {
                log("no update for " + STALE_MS / 60000 + " min");
                wanted = false;
                goneAt = now - HOLD_MS;
            }
            if (arrivalClearPending) {
                stopNow();
                arrivalClearPending = false;
            }
            if (!active) {
                if (wanted && !blocked) startNow(now);
                return;
            }
            if (!wanted && now - goneAt >= HOLD_MS) {
                stopNow();
                return;
            }
            watch(now);
            if (active && now - keptAt >= KEEP_MS) {   // the route values only, never the station event again
                car.route(km);
                car.time(min);
                keptAt = now;
            }
        } catch (RuntimeException e) {
            if (mod != null) mod.error(TAG + "car", e);
        }
    }

    private void startNow(long now) {
        int ready = car.ready(), setting = car.setting(), ind = car.indicator();
        String why = ready >= 0 && ready != READY ? "the car is not READY"
                : setting >= 0 && setting != SETTING_ON ? "Battery Conditioning is off in the car's EV settings"
                : ind == 1 ? "the car is already conditioning"
                : min > START_MIN ? "the charger is more than " + START_MIN + " min away" : null;
        if (why != null) {
            if (!why.equals(refused)) log("not started: " + why);
            refused = why;
            state = "waiting";
            return;
        }
        refused = "";
        // as the car's navigation does: route values, then "routed to a station" once
        car.route(km);
        car.time(min);
        car.pause(10);
        car.station(2, 3);
        car.pause(130);
        active = true;
        lit = false;
        startedAt = keptAt = now;
        state = ind < 0 ? "requested" : "waiting";
        log("started: " + km + " km, " + min + " min (" + source + ")");
    }

    private void stopNow() {
        car.route(KM_OFF);
        car.time(MIN_OFF);
        car.station(0, 0);
        car.pause(130);
        active = false;
        if (!state.equals("ended")) state = "off";
        refused = "";
        log("stopped");
    }

    /** the car's indicator after a start: on when the car starts to heat; going off once on is the car ending it */
    private void watch(long now) {
        int ind = car.indicator();
        if (ind == 1 && !lit) {
            lit = true;
            state = "active";
            log("the car's indicator is on, " + (now - startedAt) / 1000 + " s after the start");
        } else if (ind == 0 && lit) {
            log("the car ended it (indicator off)");
            wanted = false;
            blocked = true;
            stopNow();
            state = "ended";
        }
    }

    static int clamp(int v, int max) {
        return v < 0 ? 0 : v > max ? max : v;
    }

    private void log(String s) {
        if (mod != null) mod.log(TAG + s);
    }

    /** the car's services as HMG-API reaches them: ServiceManager and the com.hkmc classes by reflection, nothing linked */
    static final class ReflectCar implements Car {
        private Object hev, bcm;

        public int ready() {
            return hevFlag("EV_RDY");
        }

        public int setting() {
            return hevFlag("EV_BATTERYCONDITIONING");
        }

        public int indicator() {
            try {
                Object b = bcm();
                if (b == null) return -1;
                Object v = b.getClass().getMethod("getBattCondIndSta").invoke(b);
                int i = v instanceof Number ? ((Number) v).intValue() : -1;
                return i == 0 || i == 1 ? i : -1;
            } catch (Exception e) {
                return -1;
            }
        }

        public void route(int km) {
            call("setBattCondRouteDis", new Class<?>[]{int.class}, km);
        }

        public void time(int min) {
            call("setBattCondRemainTime", new Class<?>[]{int.class}, min);
        }

        public void station(int a, int b) {
            call("setBattCondEvStation", new Class<?>[]{int.class, int.class}, a, b);
        }

        public long now() {
            return android.os.SystemClock.elapsedRealtime();
        }

        public void pause(long ms) {
            try {
                Thread.sleep(ms);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        private int hevFlag(String name) {
            try {
                Object h = hev();
                if (h == null) return -1;
                int flag = Class.forName("com.hkmc.hev.HEVManager$HEVFlag").getField(name).getInt(null);
                Object v = h.getClass().getMethod("getHEVStatus", int.class).invoke(h, flag);
                return v instanceof Number ? ((Number) v).intValue() : -1;
            } catch (Exception e) {
                return -1;
            }
        }

        private void call(String method, Class<?>[] types, Object... args) {
            try {
                Object h = hev();
                if (h == null) return;
                Method m = h.getClass().getMethod(method, types);
                m.invoke(h, args);
            } catch (Exception e) {
                throw new IllegalStateException(method, e);
            }
        }

        private Object hev() throws Exception {
            if (hev == null) hev = service("HEV_SERVICE", "com.hkmc.hev.IHEVService$Stub");
            return hev;
        }

        private Object bcm() throws Exception {
            if (bcm == null) bcm = service("BCM_SERVICE", "com.hkmc.bcm.IBCMService$Stub");
            return bcm;
        }

        /** android.os.ServiceManager.getService(com.hkmc.Service.<NAME>), then <Stub>.asInterface */
        private static Object service(String field, String stub) throws Exception {
            String name = (String) Class.forName("com.hkmc.Service").getField(field).get(null);
            Object binder = Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, name);
            if (binder == null) return null;
            return Class.forName(stub).getMethod("asInterface", Class.forName("android.os.IBinder")).invoke(null, binder);
        }
    }
}
