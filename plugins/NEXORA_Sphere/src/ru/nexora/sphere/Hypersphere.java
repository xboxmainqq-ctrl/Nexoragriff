package ru.nexora.sphere;

import java.util.Random;

/**
 * Points on the surface of a 4D sphere (a 3-sphere) and their projection into 3D.
 *
 * A point of the 3-sphere is (cos e cos a, cos e sin a, sin e cos b, sin e sin b). Fixing the angle e gives
 * a torus, so the "tori" set is a family of nested tori; the curves on them keep wrapping around each other.
 */
final class Hypersphere {
    /** Distance of the 4D "camera" from the centre along W; the nearer a point is in W, the bigger it is drawn. */
    private static final double D4 = 2.3;
    /**
     * Farthest distance from the centre that a projected point can have: the 3D part of a unit 4D vector is
     * sqrt(1 - w^2) long and is scaled by D4 / (D4 - w), which peaks at w = 1 / D4 with this value.
     */
    private static final double MAX_SCALE = D4 / Math.sqrt(D4 * D4 - 1.0);

    /** Unit vectors in 4D, four numbers per point. */
    private final double[] pts;

    private Hypersphere(double[] pts) {
        this.pts = pts;
    }

    int size() {
        return pts.length / 4;
    }

    /** {@code tori} nested tori, each with {@code curves} closed curves of {@code perCurve} points. */
    static Hypersphere tori(int tori, int curves, int perCurve) {
        tori = Math.max(1, tori);
        curves = Math.max(1, curves);
        perCurve = Math.max(3, perCurve);
        double[] out = new double[tori * curves * perCurve * 4];
        int n = 0;
        for (int i = 0; i < tori; i++) {
            double eta = (i + 1.0) / (tori + 1.0) * Math.PI / 2.0;
            double ce = Math.cos(eta);
            double se = Math.sin(eta);
            int winding = 1 + i; // every torus is wound differently, so the rings do not repeat each other
            for (int c = 0; c < curves; c++) {
                double phase = Math.PI * 2.0 * c / curves;
                for (int p = 0; p < perCurve; p++) {
                    double t = Math.PI * 2.0 * p / perCurve;
                    double b = winding * t + phase;
                    out[n++] = ce * Math.cos(t);
                    out[n++] = ce * Math.sin(t);
                    out[n++] = se * Math.cos(b);
                    out[n++] = se * Math.sin(b);
                }
            }
        }
        return new Hypersphere(out);
    }

    /** {@code count} evenly random points. The seed is fixed so the cloud looks the same after a restart. */
    static Hypersphere cloud(int count, long seed) {
        count = Math.max(4, count);
        Random random = new Random(seed);
        double[] out = new double[count * 4];
        for (int i = 0; i < count; i++) {
            double a;
            double b;
            double c;
            double d;
            double len;
            do {
                a = random.nextGaussian();
                b = random.nextGaussian();
                c = random.nextGaussian();
                d = random.nextGaussian();
                len = Math.sqrt(a * a + b * b + c * c + d * d);
            } while (len < 1e-6);
            out[i * 4] = a / len;
            out[i * 4 + 1] = b / len;
            out[i * 4 + 2] = c / len;
            out[i * 4 + 3] = d / len;
        }
        return new Hypersphere(out);
    }

    /** 4x4 rotation matrix (row-major): first XW by {@code xw}, then YW by {@code yw}, then ZW by {@code zw}. */
    static double[] rotation(double xw, double yw, double zw) {
        double[] m = identity();
        m = multiply(plane(0, 3, xw), m);
        m = multiply(plane(1, 3, yw), m);
        m = multiply(plane(2, 3, zw), m);
        return m;
    }

    /**
     * Projects point {@code index} through the rotation {@code m} and spins the result around the vertical
     * axis by {@code spin}. Writes {x, y, z, t} into {@code out}: x, y and z in blocks relative to the
     * centre (the farthest point is at most {@code radius} away) and t from 0 (near in W) to 1 (far in W).
     */
    void project(int index, double[] m, double spin, double radius, double[] out) {
        int o = index * 4;
        double px = pts[o];
        double py = pts[o + 1];
        double pz = pts[o + 2];
        double pw = pts[o + 3];
        double x = m[0] * px + m[1] * py + m[2] * pz + m[3] * pw;
        double y = m[4] * px + m[5] * py + m[6] * pz + m[7] * pw;
        double z = m[8] * px + m[9] * py + m[10] * pz + m[11] * pw;
        double w = m[12] * px + m[13] * py + m[14] * pz + m[15] * pw;
        double k = D4 / (D4 - w) / MAX_SCALE * radius;
        x *= k;
        y *= k;
        z *= k;
        double cs = Math.cos(spin);
        double sn = Math.sin(spin);
        out[0] = x * cs + z * sn;
        out[1] = y;
        out[2] = -x * sn + z * cs;
        out[3] = (w + 1.0) / 2.0;
    }

    private static double[] identity() {
        return new double[]{1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};
    }

    private static double[] plane(int i, int j, double angle) {
        double[] m = identity();
        double c = Math.cos(angle);
        double s = Math.sin(angle);
        m[i * 4 + i] = c;
        m[i * 4 + j] = -s;
        m[j * 4 + i] = s;
        m[j * 4 + j] = c;
        return m;
    }

    private static double[] multiply(double[] a, double[] b) {
        double[] r = new double[16];
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 4; col++) {
                double sum = 0;
                for (int k = 0; k < 4; k++) {
                    sum += a[row * 4 + k] * b[k * 4 + col];
                }
                r[row * 4 + col] = sum;
            }
        }
        return r;
    }
}
