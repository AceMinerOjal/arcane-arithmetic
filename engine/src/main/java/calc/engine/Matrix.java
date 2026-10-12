package calc.engine;

import java.math.BigInteger;

/**
 * Exact rational matrix (guide 5.6). MatA..MatF up to 4x4. All arithmetic is
 * carried out in exact rationals so integer matrices stay exact (determinants,
 * inverses and RREF come out as fractions when necessary). Mismatched shapes
 * raise a Dimension ERROR.
 */
public final class Matrix {

    private final int rows;
    private final int cols;
    private final Rational[][] a;

    public Matrix(int rows, int cols) {
        this.rows = rows;
        this.cols = cols;
        this.a = new Rational[rows][cols];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                a[i][j] = Rational.ofLong(0);
            }
        }
    }

    public Matrix(Rational[][] values) {
        this.rows = values.length;
        this.cols = values[0].length;
        this.a = new Rational[rows][cols];
        for (int i = 0; i < rows; i++) {
            if (values[i].length != cols) {
                throw dim();
            }
            System.arraycopy(values[i], 0, a[i], 0, cols);
        }
    }

    public static Matrix of(long[][] v) {
        Rational[][] r = new Rational[v.length][v[0].length];
        for (int i = 0; i < v.length; i++) {
            for (int j = 0; j < v[i].length; j++) {
                r[i][j] = Rational.ofLong(v[i][j]);
            }
        }
        return new Matrix(r);
    }

    public static Matrix identity(int n) {
        Matrix m = new Matrix(n, n);
        for (int i = 0; i < n; i++) {
            m.a[i][i] = Rational.ofLong(1);
        }
        return m;
    }

    private static CalcException dim() {
        return new CalcException(CalcException.Kind.DIMENSION, "Dimension ERROR");
    }

    public int rows() { return rows; }
    public int cols() { return cols; }
    public Rational at(int i, int j) { return a[i][j]; }
    public void set(int i, int j, Rational v) { a[i][j] = v; }

    public boolean sameShape(Matrix o) {
        return rows == o.rows && cols == o.cols;
    }

    public Matrix add(Matrix o) {
        if (!sameShape(o)) {
            throw dim();
        }
        Matrix r = new Matrix(rows, cols);
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                r.a[i][j] = (Rational) a[i][j].add(o.a[i][j]);
            }
        }
        return r;
    }

    public Matrix sub(Matrix o) {
        if (!sameShape(o)) {
            throw dim();
        }
        Matrix r = new Matrix(rows, cols);
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                r.a[i][j] = (Rational) a[i][j].sub(o.a[i][j]);
            }
        }
        return r;
    }

    public Matrix mul(Matrix o) {
        if (cols != o.rows) {
            throw dim();
        }
        Matrix r = new Matrix(rows, o.cols);
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < o.cols; j++) {
                Rational sum = Rational.ofLong(0);
                for (int k = 0; k < cols; k++) {
                    sum = (Rational) sum.add(a[i][k].mul(o.a[k][j]));
                }
                r.a[i][j] = sum;
            }
        }
        return r;
    }

    public Matrix scale(Rational s) {
        Matrix r = new Matrix(rows, cols);
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                r.a[i][j] = (Rational) a[i][j].mul(s);
            }
        }
        return r;
    }

    public Matrix neg() {
        Matrix r = new Matrix(rows, cols);
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                r.a[i][j] = (Rational) a[i][j].neg();
            }
        }
        return r;
    }

    public Matrix transpose() {
        Matrix r = new Matrix(cols, rows);
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                r.a[j][i] = a[i][j];
            }
        }
        return r;
    }

    /** Integer power; {@code m^0} is the identity and negative powers invert. */
    public Matrix pow(int e) {
        if (rows != cols) {
            throw dim();
        }
        if (e < 0) {
            return inverse().pow(-e);
        }
        Matrix r = identity(rows);
        Matrix base = this;
        int n = e;
        while (n > 0) {
            if ((n & 1) == 1) {
                r = r.mul(base);
            }
            base = base.mul(base);
            n >>= 1;
        }
        return r;
    }

    private void requireSquare() {
        if (rows != cols) {
            throw dim();
        }
    }

    /** Determinant by cofactor expansion (exact). */
    public Rational det() {
        requireSquare();
        return detOf(a);
    }

    private static Rational detOf(Rational[][] m) {
        int n = m.length;
        if (n == 1) {
            return m[0][0];
        }
        if (n == 2) {
            return (Rational) m[0][0].mul(m[1][1]).sub(m[0][1].mul(m[1][0]));
        }
        Rational sum = Rational.ofLong(0);
        for (int j = 0; j < n; j++) {
            if (m[0][j].isZero()) {
                continue;
            }
            Rational term = (Rational) m[0][j].mul(detOf(minor(m, 0, j)));
            sum = (Rational) (j % 2 == 0 ? sum.add(term) : sum.sub(term));
        }
        return sum;
    }

    private static Rational[][] minor(Rational[][] m, int ri, int cj) {
        int n = m.length;
        Rational[][] r = new Rational[n - 1][n - 1];
        int x = 0;
        for (int i = 0; i < n; i++) {
            if (i == ri) {
                continue;
            }
            int y = 0;
            for (int j = 0; j < n; j++) {
                if (j == cj) {
                    continue;
                }
                r[x][y++] = m[i][j];
            }
            x++;
        }
        return r;
    }

    /** Matrix of cofactors (each entry signed minor, not transposed). */
    public Matrix cofactors() {
        requireSquare();
        int n = rows;
        Matrix r = new Matrix(n, n);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                Rational c = detOf(minor(a, i, j));
                r.a[i][j] = ((i + j) % 2 == 0) ? c : (Rational) c.neg();
            }
        }
        return r;
    }

    /** Inverse via adjugate / determinant (exact). */
    public Matrix inverse() {
        requireSquare();
        Rational d = det();
        if (d.isZero()) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        Matrix adj = cofactors().transpose();
        return adj.scale((Rational) Rational.ofLong(1).div(d));
    }

    /** Reduced row echelon form (exact Gauss-Jordan). */
    public Matrix rref() {
        Matrix r = new Matrix(copyArray());
        int lead = 0;
        for (int i = 0; i < rows && lead < cols; i++) {
            int pivot = -1;
            for (int k = i; k < rows; k++) {
                if (!r.a[k][lead].isZero()) {
                    pivot = k;
                    break;
                }
            }
            if (pivot < 0) {
                lead++;
                i--;
                continue;
            }
            Rational[] tmp = r.a[i];
            r.a[i] = r.a[pivot];
            r.a[pivot] = tmp;
            Rational pv = r.a[i][lead];
            for (int j = 0; j < cols; j++) {
                r.a[i][j] = (Rational) r.a[i][j].div(pv);
            }
            for (int k = 0; k < rows; k++) {
                if (k != i && !r.a[k][lead].isZero()) {
                    Rational f = r.a[k][lead];
                    for (int j = 0; j < cols; j++) {
                        r.a[k][j] = (Rational) r.a[k][j].sub(f.mul(r.a[i][j]));
                    }
                }
            }
            lead++;
        }
        return r;
    }

    private Rational[][] copyArray() {
        Rational[][] r = new Rational[rows][cols];
        for (int i = 0; i < rows; i++) {
            System.arraycopy(a[i], 0, r[i], 0, cols);
        }
        return r;
    }

    public BigInteger detNumerator() {
        return det().numerator();
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Matrix m) || !sameShape(m)) {
            return false;
        }
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                if (!a[i][j].equals(m.a[i][j])) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        return java.util.Arrays.deepHashCode(a);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < rows; i++) {
            sb.append(i == 0 ? "[" : "; ");
            for (int j = 0; j < cols; j++) {
                if (j > 0) {
                    sb.append(' ');
                }
                sb.append(a[i][j].toDisplayString());
            }
        }
        return sb.append(']').toString();
    }
}
