package com.vcorp.concierto;

import static net.minecraft.server.command.CommandManager.literal;

import it.unimi.dsi.fastutil.ints.IntList;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FireworkExplosionComponent;
import net.minecraft.component.type.FireworksComponent;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import net.minecraft.world.World;

public class VCorpConcierto implements ModInitializer {
    public static final String MOD_ID = "vcorpconcierto";
    private static final String TAG = "vcorp_show";

    private record Antes(ServerWorld mundo, double x, double y, double z, float yaw, float pitch,
                         GameMode modo, boolean puedeVolar) {}

    private static final Map<UUID, Antes> cantantes = new LinkedHashMap<>();
    private static BlockPos centro;
    private static int tick = -1;
    private static long horaAntes;
    private static Constructor obra;

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(ShowPayload.ID, ShowPayload.CODEC);

        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> dispatcher.register(
                literal("concierto")
                        .requires(s -> s.hasPermissionLevel(2))
                        .then(literal("construir")
                                .executes(c -> avisar(c.getSource(),
                                        "Esto BORRA todo en un área de 193x193 alrededor tuyo. Usa un mundo plano y escribe: /concierto construir confirmar"))
                                .then(literal("confirmar").executes(c -> construir(c.getSource()))))
                        .then(literal("empezar").executes(c -> empezar(c.getSource())))
                        .then(literal("parar").executes(c -> {
                            terminar(c.getSource().getServer());
                            return avisar(c.getSource(), "Concierto detenido.");
                        }))));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (obra != null && obra.avanzar()) obra = null;
            if (tick >= 0) show(server);
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            Antes a = cantantes.get(handler.player.getUuid());
            if (a != null) {
                restaurar(handler.player, a);
                cantantes.remove(handler.player.getUuid());
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            // por si el server se cerró a mitad del show
            ServerPlayerEntity p = handler.player;
            if (p.getCommandTags().contains(TAG) && !cantantes.containsKey(p.getUuid())) {
                escala(p, 1);
                p.setInvulnerable(false);
                p.removeCommandTag(TAG);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            terminar(server);
            obra = null;
            centro = null;
        });
    }

    private static int avisar(ServerCommandSource s, String msg) {
        s.sendFeedback(() -> Text.literal("§6[Gala] §f" + msg), false);
        return 1;
    }

    private static Path archivo(MinecraftServer server) {
        return server.getSavePath(WorldSavePath.ROOT).resolve("vcorpconcierto.txt");
    }

    private static BlockPos cargarCentro(MinecraftServer server) {
        if (centro != null) return centro;
        try {
            String[] v = Files.readString(archivo(server)).trim().split(",");
            centro = new BlockPos(Integer.parseInt(v[0]), Integer.parseInt(v[1]), Integer.parseInt(v[2]));
        } catch (IOException | RuntimeException e) {
            return null;
        }
        return centro;
    }

    private static int construir(ServerCommandSource s) {
        ServerPlayerEntity p = s.getPlayer();
        if (p == null || p.getServerWorld().getRegistryKey() != World.OVERWORLD)
            return avisar(s, "Ejecútalo tú, dentro del Overworld.");
        if (obra != null || tick >= 0) return avisar(s, "Espera: hay una obra o un concierto en curso.");
        ServerWorld w = p.getServerWorld();
        BlockPos c = p.getBlockPos().down();
        if (c.getY() - 1 < w.getBottomY() || c.getY() + Estadio.ALTURA_LIMPIEZA >= w.getTopY())
            return avisar(s, "Muy alto o muy bajo para construir aquí.");
        centro = c;
        try {
            Files.writeString(archivo(s.getServer()), c.getX() + "," + c.getY() + "," + c.getZ());
        } catch (IOException e) {
            avisar(s, "No pude guardar la posición: " + e.getMessage());
        }
        obra = new Constructor(w, c, p);
        p.changeGameMode(GameMode.CREATIVE);
        p.getAbilities().flying = true;
        p.sendAbilitiesUpdate();
        p.teleport(w, c.getX() + 0.5, c.getY() + 50, c.getZ() + 0.5, 180, 45);
        return avisar(s, "Construyendo el estadio... (tarda un poco)");
    }

    /** Construye poco a poco para no congelar el server. */
    private static final class Constructor {
        private final ServerWorld w;
        private final BlockPos c;
        private final ServerPlayerEntity jefe;
        private int x = -Estadio.RADIO, z = -Estadio.RADIO;
        private Iterator<Map.Entry<Estadio.Pos, Estadio.Mat>> bloques;

        Constructor(ServerWorld w, BlockPos c, ServerPlayerEntity jefe) {
            this.w = w;
            this.c = c;
            this.jefe = jefe;
        }

        boolean avanzar() {
            if (bloques == null) {
                BlockPos.Mutable m = new BlockPos.Mutable();
                for (int cols = 0; cols < 500; cols++) {
                    for (int y = 1; y <= Estadio.ALTURA_LIMPIEZA; y++) {
                        m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                        if (!w.getBlockState(m).isAir())
                            w.setBlockState(m, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                    }
                    if (++z > Estadio.RADIO) {
                        z = -Estadio.RADIO;
                        if (++x > Estadio.RADIO) {
                            bloques = Estadio.generar().entrySet().iterator();
                            break;
                        }
                    }
                }
                return false;
            }
            for (int i = 0; i < 2500 && bloques.hasNext(); i++) {
                var e = bloques.next();
                Estadio.Pos p = e.getKey();
                w.setBlockState(c.add(p.x(), p.y(), p.z()), estado(e.getValue()), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
            }
            if (bloques.hasNext()) return false;
            jefe.sendMessage(Text.literal("§6[Gala] §f¡Estadio listo! Escribe /concierto empezar"), false);
            return true;
        }
    }

    private static BlockState estado(Estadio.Mat m) {
        Block b = switch (m) {
            case PASTO_A -> Blocks.GREEN_CONCRETE;
            case PASTO_B -> Blocks.GREEN_TERRACOTTA;
            case PISTA -> Blocks.GRAY_CONCRETE;
            case LUZ -> Blocks.SEA_LANTERN;
            case GRADA_A -> Blocks.BLUE_CONCRETE;
            case GRADA_B -> Blocks.LIGHT_BLUE_CONCRETE;
            case GRADA_C -> Blocks.WHITE_CONCRETE;
            case PASILLO -> Blocks.PEARLESCENT_FROGLIGHT;
            case MURO -> Blocks.POLISHED_DEEPSLATE;
            case BORDE_ORO -> Blocks.GOLD_BLOCK;
            case CRISTAL -> Blocks.GLASS;
            case ESCENARIO -> Blocks.BLACK_CONCRETE;
            case BORDE_ESCENARIO -> Blocks.SHROOMLIGHT;
            case PANTALLA -> Blocks.BLUE_TERRACOTTA;
            case ORO -> Blocks.GOLD_BLOCK;
            case ORO_BRILLO -> Blocks.OCHRE_FROGLIGHT;
            case BLANCO -> Blocks.SEA_LANTERN;
            case CELESTE -> Blocks.DIAMOND_BLOCK;
            case HIERRO -> Blocks.IRON_BLOCK;
            case BEACON -> Blocks.BEACON;
            case VIDRIO_BEACON -> Blocks.WHITE_STAINED_GLASS;
            case TORRE -> Blocks.IRON_BLOCK;
            case FOCO -> Blocks.SEA_LANTERN;
        };
        return b.getDefaultState();
    }

    private static int empezar(ServerCommandSource s) {
        MinecraftServer server = s.getServer();
        BlockPos c = cargarCentro(server);
        if (c == null) return avisar(s, "Primero construye el estadio: /concierto construir confirmar");
        if (obra != null) return avisar(s, "El estadio todavía se está construyendo.");
        if (tick >= 0) return avisar(s, "El concierto ya empezó.");

        List<ServerPlayerEntity> lista = new ArrayList<>();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (ServerPlayNetworking.canSend(p, ShowPayload.ID) && p.isAlive()) lista.add(p);
            else avisar(s, p.getName().getString() + " no sube: está muerto o no tiene el mod.");
        }
        if (lista.isEmpty()) return avisar(s, "Nadie puede cantar.");

        ServerWorld w = server.getOverworld();
        horaAntes = w.getTimeOfDay();
        w.setTimeOfDay(18000);
        w.setWeather(20000, 0, false, false);

        List<String> nombres = lista.stream().map(p -> p.getName().getString()).toList();
        for (int i = 0; i < lista.size(); i++) {
            ServerPlayerEntity p = lista.get(i);
            cantantes.put(p.getUuid(), new Antes(p.getServerWorld(), p.getX(), p.getY(), p.getZ(), p.getYaw(), p.getPitch(),
                    p.interactionManager.getGameMode(), p.getAbilities().allowFlying));
            p.stopRiding();
            p.changeGameMode(GameMode.ADVENTURE);
            p.setInvulnerable(true);
            p.addCommandTag(TAG);
            p.getAbilities().allowFlying = true; // evita el kick por "volar" en los saltos
            p.sendAbilitiesUpdate();
            Coreografia.Punto q = Coreografia.cantante(0, i, lista.size());
            p.teleport(w, c.getX() + q.x(), c.getY() + q.y(), c.getZ() + q.z(), q.yaw(), 0);
        }
        ShowPayload payload = new ShowPayload(true, c, nombres);
        for (ServerPlayerEntity p : lista) ServerPlayNetworking.send(p, payload);
        tick = 0;
        return avisar(s, "¡Que empiece la Sagrada Gala!");
    }

    private static final Block[] VIDRIOS = {
        Blocks.YELLOW_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.MAGENTA_STAINED_GLASS,
        Blocks.RED_STAINED_GLASS, Blocks.LIME_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS
    };
    private static final Block[] PISO = {
        Blocks.BLACK_CONCRETE, Blocks.BLUE_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.LIGHT_BLUE_CONCRETE
    };
    private static final int[] COLORES = {0xFFD700, 0x4FC3F7, 0xFFFFFF, 0xFF3D7F, 0x66FF66, 0x9C4DFF};

    private static void show(MinecraftServer server) {
        ServerWorld w = server.getOverworld();
        for (var e : cantantes.entrySet()) {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(e.getKey());
            if (p != null) escala(p, Coreografia.escala(tick));
        }
        if (tick % 24 == 0) luces(w, tick / 24);
        boolean coro = (tick >= 720 && tick < 1104) || (tick >= 1488 && tick < 1872) || tick >= 2304;
        if (coro && tick % 16 == 0) {
            int k = tick / 16;
            double a = k * 2.39996;
            cohete(w, centro.getX() + 52 * Math.cos(a), centro.getY() + 4, centro.getZ() + 52 * Math.sin(a), k);
        }
        if (tick == Coreografia.T_CRECER || tick >= Coreografia.T_ENCOGER + 80 && tick % 8 == 0 && tick < 3480) {
            for (int i = -2; i <= 2; i++) cohete(w, centro.getX() + i * 10, centro.getY() + 4, centro.getZ() - 33, i + tick);
        }
        if (++tick >= Coreografia.FIN) terminar(server);
    }

    private static void luces(ServerWorld w, int paso) {
        for (int i = 0; i < Estadio.BEACONS.length; i++) {
            int[] b = Estadio.BEACONS[i];
            w.setBlockState(centro.add(b[0], 1, b[1]), VIDRIOS[(paso + i) % VIDRIOS.length].getDefaultState(), Block.NOTIFY_ALL);
        }
        pisoDisco(w, paso);
    }

    private static void pisoDisco(ServerWorld w, int paso) {
        for (int x = -23; x <= 23; x++) {
            for (int z = -52; z <= -33; z++) {
                int celda = Math.floorDiv(x, 4) + Math.floorDiv(z, 4);
                Block b = paso < 0 ? Blocks.BLACK_CONCRETE : PISO[Math.floorMod(celda + paso, PISO.length)];
                w.setBlockState(centro.add(x, 2, z), b.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }
    }

    private static void cohete(ServerWorld w, double x, double y, double z, int k) {
        int color = COLORES[Math.floorMod(k, COLORES.length)];
        FireworkExplosionComponent.Type tipo = Math.floorMod(k, 3) == 0
                ? FireworkExplosionComponent.Type.STAR : FireworkExplosionComponent.Type.LARGE_BALL;
        ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
        stack.set(DataComponentTypes.FIREWORKS, new FireworksComponent(2, List.of(
                new FireworkExplosionComponent(tipo, IntList.of(color), IntList.of(0xFFFFFF), true, true))));
        w.spawnEntity(new FireworkRocketEntity(w, x, y, z, stack));
    }

    private static void escala(ServerPlayerEntity p, double valor) {
        EntityAttributeInstance a = p.getAttributeInstance(EntityAttributes.GENERIC_SCALE);
        if (a != null && a.getBaseValue() != valor) a.setBaseValue(valor);
    }

    private static void restaurar(ServerPlayerEntity p, Antes a) {
        escala(p, 1);
        p.setInvulnerable(false);
        p.removeCommandTag(TAG);
        p.changeGameMode(a.modo());
        p.getAbilities().allowFlying = a.puedeVolar() || a.modo() == GameMode.CREATIVE || a.modo() == GameMode.SPECTATOR;
        if (!p.getAbilities().allowFlying) p.getAbilities().flying = false;
        p.sendAbilitiesUpdate();
        p.fallDistance = 0;
        p.teleport(a.mundo(), a.x(), a.y(), a.z(), a.yaw(), a.pitch());
    }

    private static void terminar(MinecraftServer server) {
        if (tick < 0) return;
        tick = -1;
        ShowPayload fin = new ShowPayload(false, centro, List.of());
        for (var e : cantantes.entrySet()) {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(e.getKey());
            if (p == null) continue;
            ServerPlayNetworking.send(p, fin);
            restaurar(p, e.getValue());
        }
        cantantes.clear();
        ServerWorld w = server.getOverworld();
        w.setTimeOfDay(horaAntes);
        pisoDisco(w, -1);
    }
}
