package com.vcorp.concierto.client;

import com.vcorp.concierto.Coreografia;
import com.vcorp.concierto.Letra;
import com.vcorp.concierto.ShowPayload;
import com.vcorp.concierto.VCorpConcierto;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import org.joml.Vector3f;

public class ConciertoCliente implements ClientModInitializer {
    private static boolean activo;
    private static int tick;
    private static BlockPos centro;
    private static List<String> cantantes = List.of();
    private static SoundInstance musica;
    private static Perspective vistaAntes;
    private static final Random azar = Random.create();

    private static final Vector3f[] TONOS = {
        new Vector3f(1f, 0.82f, 0.1f), new Vector3f(0.3f, 0.75f, 1f), new Vector3f(1f, 0.25f, 0.55f),
        new Vector3f(0.6f, 0.3f, 1f), new Vector3f(1f, 1f, 1f)
    };

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(ShowPayload.ID, (payload, context) -> {
            if (payload.activo()) empezar(context.client(), payload);
            else parar(context.client());
        });
        ClientTickEvents.END_CLIENT_TICK.register(ConciertoCliente::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> parar(client));
    }

    private static void empezar(MinecraftClient mc, ShowPayload p) {
        parar(mc);
        activo = true;
        tick = 0;
        centro = p.centro();
        cantantes = p.cantantes();
        vistaAntes = mc.options.getPerspective();
        mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        mc.setScreen(null);
        mc.getMusicTracker().stop();
        musica = PositionedSoundInstance.master(
                SoundEvent.of(Identifier.of(VCorpConcierto.MOD_ID, "gala")), 1.0f, 1.0f);
        mc.getSoundManager().play(musica);
    }

    private static void parar(MinecraftClient mc) {
        if (!activo) return;
        activo = false;
        if (musica != null) mc.getSoundManager().stop(musica);
        if (vistaAntes != null) mc.options.setPerspective(vistaAntes);
    }

    public static boolean activo() {
        return activo;
    }

    /** Cantante nombrado en el verso actual (si su usuario contiene Blair, Flint, etc.). */
    private static int foco(double t) {
        String linea = Letra.LINEAS[Letra.indice(t)].toLowerCase(Locale.ROOT);
        for (String clave : new String[] {"blair", "flint", "slash", "aaron", "cypher"}) {
            if (!linea.contains(clave)) continue;
            for (int i = 0; i < cantantes.size(); i++)
                if (cantantes.get(i).toLowerCase(Locale.ROOT).contains(clave)) return i;
        }
        return -1;
    }

    public static Coreografia.Toma toma(float delta) {
        double t = tick + delta;
        Coreografia.Toma c = Coreografia.camara(t, cantantes.size(), foco(t));
        return new Coreografia.Toma(c.x() + centro.getX(), c.y() + centro.getY(), c.z() + centro.getZ(),
                c.mx() + centro.getX(), c.my() + centro.getY(), c.mz() + centro.getZ());
    }

    private static void tick(MinecraftClient mc) {
        if (!activo || mc.isPaused()) return;
        ClientPlayerEntity yo = mc.player;
        if (yo == null || mc.world == null) return;
        tick++;
        if (tick >= Coreografia.FIN) {
            parar(mc);
            return;
        }
        mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);

        // cada cliente mueve a su propio jugador: se ve fluido para todos
        int i = cantantes.indexOf(yo.getName().getString());
        if (i >= 0) {
            Coreografia.Punto p = Coreografia.cantante(tick, i, cantantes.size());
            yo.getAbilities().flying = false;
            yo.setVelocity(0, 0, 0);
            yo.setPosition(centro.getX() + p.x(), centro.getY() + p.y(), centro.getZ() + p.z());
            yo.setYaw(p.yaw());
            yo.setHeadYaw(p.yaw());
            yo.setBodyYaw(p.yaw());
            yo.setPitch((float) (-10 + 8 * Math.sin(tick * Math.PI / 24)));
            if (tick > Coreografia.T_ESCENARIO && tick % 12 == 0)
                yo.swingHand((tick / 12 + i) % 2 == 0 ? Hand.MAIN_HAND : Hand.OFF_HAND);
        }
        efectos(mc);
    }

    private static void efectos(MinecraftClient mc) {
        double ox = centro.getX(), oy = centro.getY(), oz = centro.getZ();
        int n = cantantes.size();
        double s = Coreografia.escala(tick);

        // notas musicales y aura sobre cada cantante
        if (tick > Coreografia.T_ESCENARIO) {
            for (int i = 0; i < n; i++) {
                Coreografia.Punto p = Coreografia.cantante(tick, i, n);
                if (tick % 6 == 0)
                    mc.world.addParticle(ParticleTypes.NOTE, true, ox + p.x() + azar.nextGaussian() * 0.3 * s,
                            oy + p.y() + 2.3 * s, oz + p.z() + azar.nextGaussian() * 0.3 * s, azar.nextDouble(), 0, 0);
                if (s > 2 && tick % 4 == 0)
                    mc.world.addParticle(ParticleTypes.END_ROD, true, ox + p.x() + azar.nextGaussian() * 0.4 * s,
                            oy + p.y() + 0.2, oz + p.z() + azar.nextGaussian() * 0.4 * s, 0, 0.08, 0);
            }
        }
        // rayos de colores desde las 4 torres, barriendo el campo
        if (tick % 6 == 0) {
            int k = 0;
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sz = -1; sz <= 1; sz += 2, k++) {
                    double ax = ox + sx * 65, ay = oy + 42, az = oz + sz * 65;
                    double a = tick * 0.035 + k * Math.PI / 2;
                    double bx = ox + 30 * Math.cos(a), by = oy + 2, bz = oz + 30 * Math.sin(a * 1.3);
                    DustParticleEffect polvo = new DustParticleEffect(TONOS[(k + tick / 48) % TONOS.length], 4.0f);
                    for (int j = 2; j < 48; j += 3) {
                        double f = j / 48.0;
                        mc.world.addParticle(polvo, true, ax + (bx - ax) * f, ay + (by - ay) * f, az + (bz - az) * f, 0, 0, 0);
                    }
                }
            }
        }
        // público: lucecitas en las gradas haciendo la ola
        if (tick % 2 == 0) {
            for (int i = 0; i < 20; i++) {
                double a = azar.nextDouble() * Math.PI * 2;
                int fila = azar.nextInt(14);
                double r = 61.5 + fila * 2;
                double ola = Math.sin(a * 3 - tick * 0.15);
                mc.world.addParticle(new DustParticleEffect(TONOS[fila % TONOS.length], 2.0f), true,
                        ox + r * Math.cos(a), oy + 5 + fila * 2 + Math.max(0, ola), oz + r * Math.sin(a), 0, 0, 0);
            }
        }
        // nieve en el puente y en la despedida
        if (((tick >= 1872 && tick < 2304) || tick >= 3072) && tick % 2 == 0) {
            for (int i = 0; i < 25; i++)
                mc.world.addParticle(ParticleTypes.SNOWFLAKE, true, ox + (azar.nextDouble() - 0.5) * 100,
                        oy + 14 + azar.nextDouble() * 20, oz + (azar.nextDouble() - 0.5) * 100, 0, -0.15, 0);
        }
    }

    /** Barras de cine, título y karaoke. */
    public static void dibujar(DrawContext g, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int ancho = g.getScaledWindowWidth(), alto = g.getScaledWindowHeight();
        double t = tick + delta;
        int barra = (int) (alto * 0.11 * Math.min(1, t / 20.0));
        g.fill(0, 0, ancho, barra, 0xFF000000);
        g.fill(0, alto - barra, ancho, alto, 0xFF000000);

        if (t < 80) grande(g, "§6§lNUESTRA SAGRADA GALA", ancho / 2, alto / 4, 2.5f);
        if (t > Coreografia.T_ENCOGER + 40) grande(g, "§f§lFeliz Navidad, mortales", ancho / 2, alto / 3, 2.0f);

        int i = Letra.indice(t);
        grande(g, "§e§l" + Letra.LINEAS[i], ancho / 2, alto - barra - 22, 1.5f);
        if (i + 1 < Letra.LINEAS.length)
            g.drawCenteredTextWithShadow(mc.textRenderer, "§7" + Letra.LINEAS[i + 1], ancho / 2, alto - barra + 6, 0xFFFFFF);
    }

    private static void grande(DrawContext g, String texto, int x, int y, float escala) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float max = (g.getScaledWindowWidth() - 16) / (float) mc.textRenderer.getWidth(texto);
        float e = Math.min(escala, max);
        g.getMatrices().push();
        g.getMatrices().translate(x, y, 0);
        g.getMatrices().scale(e, e, 1);
        g.drawCenteredTextWithShadow(mc.textRenderer, texto, 0, 0, 0xFFFFFF);
        g.getMatrices().pop();
    }
}
