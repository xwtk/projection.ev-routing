package epp.ev;

import java.util.ArrayList;
import java.util.Arrays;

// Compile with native/ev, native/mod, the projection-tools stubs and android.jar. Run with -ea.
public final class WirelessFeaturesTest {
    private static final String BUILD = "CVEV.USA.0000.V015.012.260507";

    public static final class Group {
        private final ArrayList<Integer> mObjList = new ArrayList<Integer>(Arrays.asList(5, 19, 20, 41, 61, 62));
        public int getItemId(int index) { return mObjList.get(index); }
    }

    public static void main(String[] args) throws Exception {
        Group wireless = new Group(), usb = new Group();
        assert Ev.trialBuild(BUILD);
        for (String other : new String[]{null, "", "CVEV.CAN.0000.V015.012.260507", "CVEV.USA.0000.V015.012.260901"})
            assert !Ev.trialBuild(other);
        Ev.wirelessFeatures(null, wireless);  // before boot
        for (int c : new int[]{0, 1, 2, 3, 4, 6}) assert !Ev.filterPairing(c, 1, wireless);
        for (int t : new int[]{-1, 0, 2}) assert !Ev.filterPairing(5, t, wireless);
        assert wireless.mObjList.equals(usb.mObjList);
        assert Ev.filterPairing(5, 1, wireless);
        assert wireless.mObjList.equals(Arrays.asList(5, 19, 20, 41, 62));
        assert !Ev.filterPairing(5, 1, wireless) : "already absent";
        assert !Ev.filterPairing(1, 0, usb);
        assert usb.mObjList.equals(Arrays.asList(5, 19, 20, 41, 61, 62)) : "leaked into USB";
        System.out.println("Wireless feature checks passed");
    }
}
