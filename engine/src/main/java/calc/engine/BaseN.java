package calc.engine;

/**
 * BASE-N mode (guide 5.4). Values are held as raw two's-complement words of a
 * chosen width (16/32/64 bits) and shown simultaneously in DEC/HEX/BIN/OCT.
 * Supports And/Or/Xor/Xnor/Not/Neg and logical shifts within the word.
 */
public final class BaseN {

    public enum Base {
        DEC(10), HEX(16), BIN(2), OCT(8);

        private final int radix;

        Base(int radix) { this.radix = radix; }

        public int radix() { return radix; }
    }

    private final long bits;
    private final int wordSize;

    private BaseN(long bits, int wordSize) {
        this.bits = mask(bits, wordSize);
        this.wordSize = wordSize;
    }

    public static BaseN of(long value, int wordSize) {
        return new BaseN(value, wordSize);
    }

    public static BaseN parse(String text, Base base, int wordSize) {
        String t = text.trim().replace(" ", "");
        if (t.isEmpty()) {
            throw new CalcException(CalcException.Kind.SYNTAX, "Syntax ERROR");
        }
        try {
            long v;
            if (base == Base.DEC) {
                v = Long.parseLong(stripPlus(t));
            } else {
                boolean neg = t.startsWith("-");
                String body = stripPlus(neg ? t.substring(1) : t);
                v = Long.parseUnsignedLong(body, base.radix());
                if (neg) {
                    v = -v;
                }
            }
            return new BaseN(v, wordSize);
        } catch (NumberFormatException e) {
            throw new CalcException(CalcException.Kind.SYNTAX, "Syntax ERROR");
        }
    }

    private static String stripPlus(String t) {
        return t.startsWith("+") ? t.substring(1) : t;
    }

    private static long mask(long v, int wordSize) {
        if (wordSize >= 64) {
            return v;
        }
        long m = (1L << wordSize) - 1;
        return v & m;
    }

    public int wordSize() { return wordSize; }

    /** Sign-extended value for DEC display / arithmetic. */
    public long signedValue() {
        if (wordSize >= 64) {
            return bits;
        }
        long m = (1L << wordSize) - 1;
        long v = bits & m;
        long signBit = 1L << (wordSize - 1);
        return (v & signBit) != 0 ? v | ~m : v;
    }

    public String inBase(Base base) {
        if (base == Base.DEC) {
            return Long.toString(signedValue());
        }
        long m = mask(bits, wordSize);
        switch (base) {
            case HEX:
                return Long.toHexString(m).toUpperCase(java.util.Locale.ROOT);
            case OCT:
                return Long.toOctalString(m);
            case BIN:
                String s = Long.toBinaryString(m);
                StringBuilder sb = new StringBuilder();
                for (int i = s.length(); i < wordSize; i++) {
                    sb.append('0');
                }
                return sb.append(s).toString();
            default:
                throw new IllegalStateException();
        }
    }

    public String allBases() {
        return "DEC " + inBase(Base.DEC)
                + "\nHEX " + inBase(Base.HEX)
                + "\nBIN " + inBase(Base.BIN)
                + "\nOCT " + inBase(Base.OCT);
    }

    public BaseN and(BaseN o) { return new BaseN(bits & o.bits, wordSize); }
    public BaseN or(BaseN o) { return new BaseN(bits | o.bits, wordSize); }
    public BaseN xor(BaseN o) { return new BaseN(bits ^ o.bits, wordSize); }
    public BaseN xnor(BaseN o) { return new BaseN(~(bits ^ o.bits), wordSize); }
    public BaseN not() { return new BaseN(~bits, wordSize); }
    public BaseN neg() { return new BaseN(-signedValue(), wordSize); }
    public BaseN logicalShl(int n) {
        requireShift(n);
        return new BaseN(bits << n, wordSize);
    }

    public BaseN logicalShr(int n) {
        requireShift(n);
        return new BaseN((bits & mask(-1L, wordSize)) >>> n, wordSize);
    }

    private void requireShift(int n) {
        if (n < 0 || n >= wordSize) {
            throw new CalcException(CalcException.Kind.RANGE, "Range ERROR");
        }
    }

    @Override
    public String toString() {
        return inBase(Base.DEC);
    }
}
