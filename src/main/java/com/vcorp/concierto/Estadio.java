package com.vcorp.concierto;

import java.util.LinkedHashMap;
import java.util.Map;

/** Plano del estadio (193 x 193). Coordenadas relativas al centro; y=0 es el suelo. */
public final class Estadio {
    public static final int RADIO = 96;
    public static final int ALTURA_LIMPIEZA = 46;

    public enum Mat {
        PASTO_A, PASTO_B, PISTA, LUZ, GRADA_A, GRADA_B, GRADA_C, PASILLO, MURO, BORDE_ORO, CRISTAL,
        ESCENARIO, BORDE_ESCENARIO, PANTALLA, ORO, ORO_BRILLO, BLANCO, CELESTE, HIERRO, BEACON, VIDRIO_BEACON, TORRE, FOCO
    }

    public record Pos(int x, int y, int z) {}

    /** Posiciones de los 8 rayos de luz (beacons). */
    public static final int[][] BEACONS = {
        {55, 0}, {-55, 0}, {0, 56}, {40, 40}, {-40, 40}, {42, -36}, {-42, -36}, {0, -58}
    };

    public static Map<Pos, Mat> generar() {
        Map<Pos, Mat> m = new LinkedHashMap<>();
        // Campo y gradas
        for (int x = -RADIO; x <= RADIO; x++) {
            for (int z = -RADIO; z <= RADIO; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > 92.5) continue;
                if (r <= 60.5) {
                    Mat suelo = Math.floorMod(x, 8) == 0 && Math.floorMod(z, 8) == 0 ? Mat.LUZ
                            : (Math.floorMod(Math.floorDiv(x, 6), 2) == 0 ? Mat.PASTO_A : Mat.PASTO_B);
                    if (r > 58.5) suelo = Mat.PISTA;
                    m.put(new Pos(x, 0, z), suelo);
                    continue;
                }
                m.put(new Pos(x, 0, z), Mat.PISTA);
                double grados = Math.toDegrees(Math.atan2(z, x)) + 180;
                boolean pasillo = (grados % 22.5) < 1.4;
                if (r <= 88.5) {
                    int fila = (int) ((r - 60.5) / 2.0);
                    int h = 3 + fila * 2;
                    Mat color = pasillo ? Mat.PASILLO : (fila < 5 ? Mat.GRADA_A : fila < 10 ? Mat.GRADA_B : Mat.GRADA_C);
                    m.put(new Pos(x, h, z), color);
                    m.put(new Pos(x, h - 1, z), Mat.MURO);
                    if (r <= 62.0) {
                        for (int y = 1; y < h; y++) m.put(new Pos(x, y, z), Mat.MURO);
                        m.put(new Pos(x, h + 1, z), Mat.CRISTAL);
                    }
                } else {
                    boolean columna = (grados % 11.25) < 1.2;
                    for (int y = 1; y <= 34; y++) {
                        Mat mat = columna ? Mat.BORDE_ORO : (y % 11 == 0 ? Mat.LUZ : Mat.MURO);
                        m.put(new Pos(x, y, z), mat);
                    }
                    m.put(new Pos(x, 35, z), Mat.BORDE_ORO);
                }
            }
        }
        // Torres de focos
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int cx = sx * 65, cz = sz * 65;
                for (int y = 1; y <= 42; y++) m.put(new Pos(cx, y, cz), Mat.TORRE);
                for (int a = -3; a <= 3; a++) {
                    for (int y = 40; y <= 44; y++) m.put(new Pos(cx + a, y, cz - a * sx * sz), Mat.FOCO);
                }
            }
        }
        // Escenario
        for (int x = -24; x <= 24; x++) {
            for (int z = -52; z <= -32; z++) {
                boolean borde = x == -24 || x == 24 || z == -32;
                m.put(new Pos(x, 1, z), borde ? Mat.BORDE_ESCENARIO : Mat.PANTALLA);
                m.put(new Pos(x, 2, z), borde ? Mat.BORDE_ORO : Mat.ESCENARIO);
            }
        }
        // Pantalla gigante con la corona y la estrella de la Gala
        for (int x = -26; x <= 26; x++) {
            for (int y = 1; y <= 34; y++) {
                Mat mat = Mat.PANTALLA;
                if (Math.abs(x) == 26 || y == 34) mat = Mat.BORDE_ORO;
                int ax = Math.abs(x);
                // corona: base + 5 picos
                if (y >= 6 && y <= 9 && ax <= 17) mat = (y == 7 || y == 8) && x % 5 == 0 ? Mat.CELESTE : Mat.ORO;
                if (y >= 10) {
                    int pico = Math.max(Math.max(21 - y - ax * 2, 17 - y - Math.abs(ax - 8)), 18 - y - Math.abs(ax - 15));
                    if (pico >= 0) mat = x < 0 ? Mat.BLANCO : Mat.ORO;
                }
                // estrella y rayo de luz
                int dy = Math.abs(y - 27);
                if (y >= 19 && y < 27 && ax <= (27 - y) / 4) mat = Mat.ORO_BRILLO;
                if ((ax == 0 && dy <= 6) || (dy == 0 && ax <= 6) || (ax == dy && ax <= 3) || ax + dy <= 2) mat = Mat.ORO_BRILLO;
                m.put(new Pos(x, y, -54), mat);
            }
        }
        // Beacons (rayos de colores)
        for (int[] b : BEACONS) {
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) m.put(new Pos(b[0] + dx, -1, b[1] + dz), Mat.HIERRO);
            m.put(new Pos(b[0], 0, b[1]), Mat.BEACON);
            m.put(new Pos(b[0], 1, b[1]), Mat.VIDRIO_BEACON);
        }
        return m;
    }
}
