// Differential check of siyo_rt_format_double against the JVM's Double.toString.
// Prints "<hex bits>\t<Double.toString>" for n doubles drawn from seed:
//   java Gen.java SEED N > values.txt
// then: cp src/main/resources/siyollvm/runtime/siyo_rt.{c,h} beside harness.c;
//   $SIYOLLVM_CLANG -O1 -std=c11 -w -pthread harness.c -o harness && ./harness values.txt
// (every command through bounded.py). Seeds 20261207 and 777, 10^6 each: 0 mismatches.
import java.util.SplittableRandom;
public class Gen {
    public static void main(String[] a) {
        long seed = Long.parseLong(a[0]); int n = Integer.parseInt(a[1]);
        SplittableRandom r = new SplittableRandom(seed);
        StringBuilder sb = new StringBuilder(1 << 20);
        java.io.PrintStream out = new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), false);
        for (int i = 0; i < n; i++) {
            long bits;
            int kind = r.nextInt(10);
            if (kind < 5) bits = r.nextLong();
            else if (kind < 7) { // plain range and its edges: exponent 2^-12 .. 2^25
                long e = 1023 - 12 + r.nextInt(38);
                bits = (e << 52) | (r.nextLong() & 0xFFFFFFFFFFFFFL) | (r.nextBoolean() ? Long.MIN_VALUE : 0);
            } else if (kind < 8) bits = r.nextLong() & 0x800FFFFFFFFFFFFFL; // subnormal
            else if (kind < 9) { // short decimals: up to 6 digits, any exponent
                long m = 1 + r.nextLong(999999);
                int e = r.nextInt(-330, 310);
                bits = Double.doubleToRawLongBits(Double.parseDouble(m + "e" + e));
            } else { // powers of two and integers
                bits = r.nextBoolean() ? ((long) r.nextInt(2047) << 52) : Double.doubleToRawLongBits((double) r.nextLong(1L << 62));
            }
            double d = Double.longBitsToDouble(bits);
            sb.append(Long.toHexString(bits)).append('\t').append(Double.toString(d)).append('\n');
            if (sb.length() > (1 << 20)) { out.print(sb); sb.setLength(0); }
        }
        out.print(sb); out.flush();
    }
}
