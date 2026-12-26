package com.vcorp.concierto;

/**
 * Coreografía y cámaras. Todo depende solo del tiempo (ticks desde que empieza
 * la canción), así servidor y clientes quedan sincronizados.
 */
public final class Coreografia {
    public static final int FIN = 3520;
    public static final int T_ESCENARIO = 200;   // llegan al frente
    public static final int T_CRECER = 720;      // primer coro: gigantes
    public static final int T_DESFILE = 1488;    // segundo coro: recorren el estadio
    public static final int T_EN_PISTA = 1600;
    public static final int T_VOLVER = 3072;
    public static final int T_EN_CASA = 3192;
    public static final int T_ENCOGER = 3300;
    public static final double GIGANTE = 8.0;

    private static final double RX = 42, RZ = 34, CZ = 9;

    public record Punto(double x, double y, double z, float yaw) {}

    public record Toma(double x, double y, double z, double mx, double my, double mz) {}

    private static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }

    private static double suave(double v) { v = clamp(v); return v * v * (3 - 2 * v); }

    private static double mezcla(double a, double b, double p) { return a + (b - a) * p; }

    public static double escala(double t) {
        double crecer = suave((t - T_CRECER) / 100.0);
        double encoger = suave((t - T_ENCOGER) / 100.0);
        return 1 + (GIGANTE - 1) * crecer * (1 - encoger);
    }

    /** Lugar en la fila del escenario. */
    private static double[] casa(int i, int n) {
        int porFila = 7;
        int fila = i / porFila;
        int enFila = Math.min(porFila, n - fila * porFila);
        int col = i % porFila;
        double x = (col - (enFila - 1) / 2.0) * 6.0;
        double z = -37 - (fila % 3) * 5.5;
        return new double[] {x + 0.5, 3, z + 0.5};
    }

    /** Lugar inicial en el campo, mirando al escenario. */
    private static double[] inicio(int i, int n) {
        double[] c = casa(i, n);
        return new double[] {c[0], 1, c[2] + 40};
    }

    /** Punto del recorrido; fase 0..1 es una vuelta, empieza frente al escenario. */
    private static double[] vuelta(double fase) {
        double a = -Math.PI / 2 + fase * Math.PI * 2;
        return new double[] {RX * Math.cos(a) + 0.5, 1, CZ + RZ * Math.sin(a) + 0.5};
    }

    private static double fase(double t, int i, int n) {
        double separacion = Math.min(9.0, 230.0 / Math.max(1, n)) / 239.0;
        return clamp((t - T_EN_PISTA) / (double) (T_VOLVER - T_EN_PISTA)) - i * separacion;
    }

    private static double[] salto(double[] a, double[] b, double p, boolean subiendo, double alto) {
        double s = suave(p);
        double py = subiendo ? suave(p * 3) : suave(p * 3 - 2);
        return new double[] {
            mezcla(a[0], b[0], s), mezcla(a[1], b[1], py) + Math.sin(Math.PI * clamp(p)) * alto, mezcla(a[2], b[2], s)
        };
    }

    public static Punto cantante(double t, int i, int n) {
        double[] p;
        float yaw = 0; // 0 = mira al sur, hacia el público
        boolean bailando = false;
        if (t < 40) {
            p = inicio(i, n);
            yaw = 180;
        } else if (t < T_ESCENARIO) {
            p = salto(inicio(i, n), casa(i, n), (t - 40) / (T_ESCENARIO - 40.0), true, 7);
            yaw = t < T_ESCENARIO - 30 ? 180 : 0;
        } else if (t < T_DESFILE) {
            p = casa(i, n);
            bailando = true;
        } else if (t < T_EN_PISTA) {
            p = salto(casa(i, n), vuelta(fase(T_EN_PISTA, i, n)), (t - T_DESFILE) / (double) (T_EN_PISTA - T_DESFILE), false, 12);
        } else if (t < T_VOLVER) {
            p = vuelta(fase(t, i, n));
            double[] q = vuelta(fase(t, i, n) + 0.004);
            yaw = (float) Math.toDegrees(Math.atan2(-(q[0] - p[0]), q[2] - p[2]));
            // cada dos versos giran a saludar a las gradas
            if (((int) (t - T_EN_PISTA) / 96) % 2 == 1) yaw = (float) Math.toDegrees(Math.atan2(-p[0], p[2] - CZ));
            bailando = true;
        } else if (t < T_EN_CASA) {
            p = salto(vuelta(fase(T_VOLVER, i, n)), casa(i, n), (t - T_VOLVER) / (double) (T_EN_CASA - T_VOLVER), true, 12);
        } else {
            p = casa(i, n);
            bailando = t < T_ENCOGER;
        }
        double y = p[1];
        if (bailando) y += Math.abs(Math.sin(Math.PI * (t + (i % 2) * 6) / 12.0)) * 0.35 * Math.sqrt(escala(t));
        return new Punto(p[0], y, p[2], yaw);
    }

    /** Cámara cinemática. foco = cantante nombrado en la letra, o -1. */
    public static Toma camara(double t, int n, int foco) {
        Toma c = tomaLibre(t, n, foco);
        double x = c.x(), y = c.y(), z = c.z();
        // la cámara nunca atraviesa gradas, pantalla ni escenario
        double r = Math.hypot(x, z);
        if (r > 57) {
            x *= 57 / r;
            z *= 57 / r;
        }
        z = Math.max(z, -52);
        if (Math.abs(x) < 27 && z < -30) y = Math.max(y, 4.2);
        y = Math.max(y, 2.2);
        return new Toma(x, y, z, c.mx(), c.my(), c.mz());
    }

    private static Toma tomaLibre(double t, int n, int foco) {
        if (t < 120) { // vuelo aéreo de apertura
            double p = suave(t / 120.0);
            return new Toma(mezcla(-50, -14, p), mezcla(75, 26, p), mezcla(75, 40, p), 0, 6, -30);
        }
        boolean desfile = t >= T_DESFILE && t < T_VOLVER;
        int corte = (int) (t / 96);
        double p = (t % 96) / 96.0;
        int quien = foco >= 0 ? foco : corte % Math.max(1, n);
        Punto c = cantante(t, quien, n);
        double s = escala(t);
        double cara = c.y() + 1.5 * s;

        if (t >= T_ENCOGER + 60) { // despedida: la cámara se aleja hacia el cielo
            double q = suave((t - T_ENCOGER - 60) / 160.0);
            return new Toma(0, mezcla(9, 70, q), mezcla(-18, 55, q), 0, mezcla(6, 14, q), -45);
        }
        int tipo = foco >= 0 ? 0 : corte % 5;
        // los saltos se ven mejor desde lejos
        if ((t >= T_DESFILE && t < T_EN_PISTA) || (t >= T_VOLVER && t < T_EN_CASA)) tipo = 1;
        if (t >= T_CRECER && t < T_CRECER + 96) tipo = 4;

        double fx = -Math.sin(Math.toRadians(c.yaw())), fz = Math.cos(Math.toRadians(c.yaw()));
        switch (tipo) {
            case 0 -> { // primer plano
                double d = 3.5 + 2.4 * s - p * s * 0.5;
                double lado = (p - 0.5) * 1.6 * s;
                return new Toma(c.x() + fx * d - fz * lado, cara, c.z() + fz * d + fx * lado, c.x(), cara - 0.15 * s, c.z());
            }
            case 1 -> { // órbita grande
                double a = Math.PI * 0.2 + t * 0.004;
                double r = desfile ? 52 : 46;
                return new Toma(r * Math.cos(a), 36 + 8 * Math.sin(t * 0.01), r * Math.sin(a), c.x() * 0.6, c.y() + s, c.z() * 0.6);
            }
            case 2 -> { // contrapicado
                double d = 5 + 2.2 * s;
                return new Toma(c.x() + fx * d + (p - 0.5) * 6, desfile ? 2.2 : 4.2, c.z() + fz * d, c.x(), cara, c.z());
            }
            case 3 -> { // travelling lateral
                double d = 5 + 2.6 * s;
                double av = (p - 0.5) * 10;
                return new Toma(c.x() + fz * d + fx * av, c.y() + 1.0 * s + 1, c.z() - fx * d + fz * av, c.x(), c.y() + s, c.z());
            }
            default -> { // grúa de frente al escenario
                return new Toma(mezcla(-20, 20, p), mezcla(8, 24, p) + s, desfile ? 30 : 8, c.x() * 0.3, 6 + s, desfile ? c.z() : -40);
            }
        }
    }
}
