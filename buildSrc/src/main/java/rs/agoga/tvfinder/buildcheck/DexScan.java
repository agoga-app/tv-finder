package rs.agoga.tvfinder.buildcheck;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Čitanje tabela string_ids, type_ids i method_ids iz jednog classes*.dex (format dex: header na 0x38..0x5C).
 * Koriste ga provere release APK-a u app/build.gradle.kts: checkReleaseDexLogging (M5, Log.v/d/i) i
 * checkReleaseNoTestCode (#255, bez androidx.test i compose ui-test). Pod JVM testom (N10): DexScanTest.
 */
public final class DexScan {
    private DexScan() {}

    /** Poziv metoda iz tabele method_ids: klasa kao deskriptor ("Landroid/util/Log;") i ime metoda. */
    public static final class MethodRef {
        public final String owner;
        public final String name;

        public MethodRef(String owner, String name) {
            this.owner = owner;
            this.name = name;
        }

        @Override
        public String toString() {
            return owner + "->" + name;
        }
    }

    /** Svi deskriptori iz type_ids (klase koje dex definiše ili na koje upućuje). */
    public static List<String> types(byte[] dex) {
        ByteBuffer buf = header(dex);
        int typeIdsSize = buf.getInt(0x40);
        int typeIdsOff = buf.getInt(0x44);
        List<String> out = new ArrayList<>(typeIdsSize);
        for (int t = 0; t < typeIdsSize; t++) {
            out.add(string(dex, buf, buf.getInt(typeIdsOff + 4 * t)));
        }
        return out;
    }

    /** Svi unosi iz method_ids. */
    public static List<MethodRef> methods(byte[] dex) {
        ByteBuffer buf = header(dex);
        int typeIdsOff = buf.getInt(0x44);
        int methodIdsSize = buf.getInt(0x58);
        int methodIdsOff = buf.getInt(0x5C);
        List<MethodRef> out = new ArrayList<>(methodIdsSize);
        for (int m = 0; m < methodIdsSize; m++) {
            int at = methodIdsOff + 8 * m;
            int cls = buf.getShort(at) & 0xFFFF;
            int name = buf.getInt(at + 4);
            out.add(new MethodRef(string(dex, buf, buf.getInt(typeIdsOff + 4 * cls)), string(dex, buf, name)));
        }
        return out;
    }

    /** Imena metoda android.util.Log iz skupa {v, d, i} na koje dex upućuje (M5). */
    public static List<String> diagnosticLogCalls(byte[] dex) {
        List<String> out = new ArrayList<>();
        for (MethodRef m : methods(dex)) {
            if (m.owner.equals("Landroid/util/Log;") && (m.name.equals("v") || m.name.equals("d") || m.name.equals("i"))) {
                out.add(m.name);
            }
        }
        return out;
    }

    /** Tipovi iz test biblioteka (#255): androidx.test i androidx.compose.ui.test ne smeju u release. */
    public static List<String> testTypes(byte[] dex) {
        List<String> out = new ArrayList<>();
        for (String t : types(dex)) {
            String base = t.replaceFirst("^\\[+", "");
            if (base.startsWith("Landroidx/test/") || base.startsWith("Landroidx/compose/ui/test/")) out.add(t);
        }
        return out;
    }

    private static ByteBuffer header(byte[] dex) {
        if (dex.length < 0x70 || dex[0] != 'd' || dex[1] != 'e' || dex[2] != 'x' || dex[3] != '\n') {
            throw new IllegalArgumentException("nije dex fajl (magic dex\\n)");
        }
        return ByteBuffer.wrap(dex).order(ByteOrder.LITTLE_ENDIAN);
    }

    /** string_data_item: uleb128 dužina u UTF-16 jedinicama, pa MUTF-8 bajtovi do nule. */
    private static String string(byte[] dex, ByteBuffer buf, int idx) {
        int stringIdsOff = buf.getInt(0x3C);
        int pos = buf.getInt(stringIdsOff + 4 * idx);
        while ((dex[pos] & 0x80) != 0) pos++; // preskoči uleb128 dužinu
        pos++;
        int end = pos;
        while (dex[end] != 0) end++;
        return new String(dex, pos, end - pos, StandardCharsets.UTF_8);
    }
}
