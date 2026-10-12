package calc.engine;

/**
 * 2D/3D vector (guide 5.7). VctA..VctD up to 3 dimensions: addition,
 * subtraction, dot product, cross product (3D only), norm, unit vector and the
 * angle between two vectors.
 */
public final class Vector3 {

    private final double[] v;

    public Vector3(double... components) {
        if (components.length < 2 || components.length > 3) {
            throw new CalcException(CalcException.Kind.DIMENSION, "Dimension ERROR");
        }
        this.v = components.clone();
        for (double c : v) {
            if (Double.isNaN(c) || Double.isInfinite(c)) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
        }
    }

    public int dim() { return v.length; }
    public double get(int i) { return v[i]; }

    public Vector3 add(Vector3 o) {
        requireSameDim(o);
        double[] r = new double[dim()];
        for (int i = 0; i < r.length; i++) {
            r[i] = v[i] + o.v[i];
        }
        return new Vector3(r);
    }

    public Vector3 sub(Vector3 o) {
        requireSameDim(o);
        double[] r = new double[dim()];
        for (int i = 0; i < r.length; i++) {
            r[i] = v[i] - o.v[i];
        }
        return new Vector3(r);
    }

    public Vector3 scale(double s) {
        double[] r = new double[dim()];
        for (int i = 0; i < r.length; i++) {
            r[i] = v[i] * s;
        }
        return new Vector3(r);
    }

    public double dot(Vector3 o) {
        requireSameDim(o);
        double s = 0.0;
        for (int i = 0; i < v.length; i++) {
            s += v[i] * o.v[i];
        }
        return s;
    }

    public Vector3 cross(Vector3 o) {
        if (dim() != 3 || o.dim() != 3) {
            throw new CalcException(CalcException.Kind.DIMENSION, "Dimension ERROR");
        }
        return new Vector3(
                v[1] * o.v[2] - v[2] * o.v[1],
                v[2] * o.v[0] - v[0] * o.v[2],
                v[0] * o.v[1] - v[1] * o.v[0]);
    }

    public double norm() {
        double s = 0.0;
        for (double c : v) {
            s += c * c;
        }
        return Math.sqrt(s);
    }

    public Vector3 unit() {
        double n = norm();
        if (n == 0.0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        return scale(1.0 / n);
    }

    /** Angle between two vectors in radians (0..pi). */
    public double angle(Vector3 o) {
        double denom = norm() * o.norm();
        if (denom == 0.0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        double c = dot(o) / denom;
        c = Math.max(-1.0, Math.min(1.0, c));
        return Math.acos(c);
    }

    private void requireSameDim(Vector3 o) {
        if (dim() != o.dim()) {
            throw new CalcException(CalcException.Kind.DIMENSION, "Dimension ERROR");
        }
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Vector3 u) || dim() != u.dim()) {
            return false;
        }
        for (int i = 0; i < v.length; i++) {
            if (Double.compare(v[i], u.v[i]) != 0) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        return java.util.Arrays.hashCode(v);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < v.length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            if (v[i] == Math.rint(v[i]) && Math.abs(v[i]) < 1e15) {
                sb.append((long) v[i]);
            } else {
                sb.append(v[i]);
            }
        }
        return sb.append(']').toString();
    }
}
