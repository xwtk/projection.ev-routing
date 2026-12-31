package epp.ev;

import org.egmp.carplay.ev.app.VehicleSource;

// javac -cp <org.json jar>:<android.jar>:<projection-tools stubs> -d out native/aa/*.java native/ev/*.java native/mod/org/egmp/carplay/ev/app/*.java native/tests/BatteryDataTest.java
// java -ea -cp out:<org.json jar>:<android.jar> epp.ev.BatteryDataTest
public final class BatteryDataTest {
    public static void main(String[] args) throws Exception {
        assert VehicleSource.charging(0, 0) == 0 : "driving";
        assert VehicleSource.charging(1, 0) == 1 : "AC";
        assert VehicleSource.charging(1, 1) == 1 && VehicleSource.charging(0, 1) == 1 : "DC";
        assert VehicleSource.charging(-1, 0) == -1 && VehicleSource.charging(255, 255) == -1 : "no answer isn't \"not charging\"";

        String[][] cars = {{"Hyundai IONIQ 5", "2155"}, {"Hyundai IONIQ 6", "2098"}, {"Kia EV6", "2155"}, {"Kia Niro EV", "2136"}};
        for (String[] car : cars) {
            String profile = Profile.forCar(new Car(Car.ELECTRIC, car[0], 38700, "USA"));
            VehicleSource source = new VehicleSource(new Object(), profile);
            int kg = Profile.massKg(profile);
            assert kg == Integer.parseInt(car[1]) : car[0] + " " + kg;
            VehicleSource.Snapshot s = source.poll();   // off the car: nothing answers
            assert s.values.length == 11 && s.values[7] == 0 && s.values[10] == 0 : "a reading was made up";
            byte[] f = AaModel.frame(s, source.roadWhPerM, kg);
            // message type, 23 {, 1 {, 2 { 1: kg
            int[] at = {4};
            varint(f, at);
            assert f[at[0]++] == 0x0a;
            varint(f, at);
            assert f[at[0]++] == 0x12;
            varint(f, at);
            assert f[at[0]++] == 0x08 && varint(f, at) == kg : "mass_kilograms";
        }
        System.out.println("ok   charging flag and mass");
    }

    private static int varint(byte[] b, int[] at) {
        int v = 0;
        for (int shift = 0; ; shift += 7) {
            int x = b[at[0]++];
            v |= (x & 127) << shift;
            if (x >= 0) return v;
        }
    }
}
