package com.macro;

import net.minecraft.client.MinecraftClient;
import net.minecraft.command.argument.EntityAnchorArgumentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** Grava os passos e depois reproduz. */
public class Engine {
    private final Data data;

    private List<Data.Step> recording;
    private String recordingName;
    private int sinceLast;

    private List<Data.Step> playing;
    private int index, loops, wait, waited;
    private String problem = "";

    public Engine(Data data) {
        this.data = data;
    }

    public boolean isRecording() { return recording != null; }

    public boolean isPlaying() { return playing != null; }

    // ---------- gravação ----------

    public void startRecording(String name) {
        stop(null);
        recording = new ArrayList<>();
        recordingName = name;
        sinceLast = 0;
        say("Gravando \"" + name + "\". Faça a jogada e aperte H para salvar.");
    }

    public void stopRecording() {
        if (recording == null) return;
        if (recording.isEmpty()) {
            say("Nada foi gravado.");
        } else {
            data.macros.put(recordingName, recording);
            data.selected = recordingName;
            data.save();
            say("Macro \"" + recordingName + "\" salva com " + recording.size() + " passos. J liga/desliga.");
        }
        recording = null;
    }

    private Data.Step add(String type) {
        Data.Step step = new Data.Step();
        step.type = type;
        step.delay = Math.min(sinceLast, 100);
        sinceLast = 0;
        recording.add(step);
        return step;
    }

    public void recordText(String type, String text) {
        if (recording != null) add(type).text = text;
    }

    public void recordClose() {
        if (recording != null) add("CLOSE");
    }

    /** Segurar o botão repete o evento; ignora repetições muito próximas. */
    private boolean duplicate(String type) {
        return !recording.isEmpty() && sinceLast < 4 && recording.get(recording.size() - 1).type.equals(type);
    }

    public void recordEntity(Entity entity, boolean attack) {
        if (recording == null || duplicate("ENTITY")) return;
        Data.Step step = add("ENTITY");
        step.text = entityKey(entity);
        step.attack = attack;
    }

    public void recordBlock(BlockHitResult hit) {
        if (recording == null || duplicate("BLOCK")) return;
        Data.Step step = add("BLOCK");
        BlockPos p = hit.getBlockPos();
        step.pos = new int[]{p.getX(), p.getY(), p.getZ()};
        step.side = hit.getSide().name();
    }

    public void recordClick(int slotId, int button, SlotActionType type, PlayerEntity player) {
        if (recording == null) return;
        ScreenHandler handler = player.currentScreenHandler;
        Data.Step step = add("CLICK");
        step.slot = slotId;
        step.button = button;
        step.action = type.name();
        step.container = handler != player.playerScreenHandler;
        step.text = "";
        if (slotId >= 0 && slotId < handler.slots.size()) {
            Slot slot = handler.slots.get(slotId);
            step.inventory = slot.inventory instanceof PlayerInventory;
            step.text = itemKey(slot.getStack());
        }
    }

    // ---------- reprodução ----------

    public void toggle() {
        if (playing != null) {
            stop("desligada");
            return;
        }
        if (recording != null) {
            say("Termine a gravação antes (H).");
            return;
        }
        List<Data.Step> steps = data.current();
        if (steps.isEmpty()) {
            say("Nenhuma macro selecionada. Aperte H para gravar.");
            return;
        }
        playing = steps;
        index = 0;
        loops = 0;
        waited = 0;
        wait = 0;
        say("Macro \"" + data.selected + "\" ligada.");
    }

    public void stop(String reason) {
        if (playing != null && reason != null) say("Macro parada: " + reason + " (" + loops + " repetições)");
        playing = null;
    }

    public void tick(MinecraftClient client) {
        if (client.player == null) {
            playing = null;
            recording = null;
            return;
        }
        if (recording != null) sinceLast++;
        if (playing == null) return;
        if (!client.player.isAlive()) {
            stop("você morreu");
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        Data.Step step = playing.get(index);
        if (!run(client, step)) {
            if (playing != null && ++waited > 100) stop("passo " + (index + 1) + "/" + playing.size() + ": " + problem);
            return;
        }
        waited = 0;
        if (++index >= playing.size()) {
            index = 0;
            loops++;
            if (data.repeats > 0 && loops >= data.repeats) {
                stop("terminou");
                return;
            }
            wait = Math.max(20, data.minDelay);
        } else {
            wait = Math.max(playing.get(index).delay, data.minDelay);
        }
    }

    /** Retorna false se ainda precisa esperar. */
    private boolean run(MinecraftClient client, Data.Step step) {
        problem = "não ficou disponível (" + step.type + "; há uma tela aberta ou o alvo está longe?)";
        switch (step.type) {
            case "COMMAND" -> client.player.networkHandler.sendChatCommand(step.text);
            case "CHAT" -> client.player.networkHandler.sendChatMessage(step.text);
            case "CLOSE" -> client.player.closeHandledScreen();
            case "ENTITY" -> {
                return useEntity(client, step);
            }
            case "BLOCK" -> {
                return useBlock(client, step);
            }
            case "CLICK" -> {
                return click(client, step);
            }
            default -> { }
        }
        return true;
    }

    private boolean useEntity(MinecraftClient client, Data.Step step) {
        if (client.currentScreen != null) return false;
        Entity best = null;
        for (Entity e : client.world.getEntities()) {
            if (e == client.player || !entityKey(e).equals(step.text) || client.player.distanceTo(e) > 4.5f) continue;
            if (best == null || client.player.distanceTo(e) < client.player.distanceTo(best)) best = e;
        }
        if (best == null) return false;
        client.player.lookAt(EntityAnchorArgumentType.EntityAnchor.EYES, best.getBoundingBox().getCenter());
        if (step.attack) {
            client.interactionManager.attackEntity(client.player, best);
        } else if (!client.interactionManager
                .interactEntityAtLocation(client.player, best, new EntityHitResult(best), Hand.MAIN_HAND).isAccepted()) {
            client.interactionManager.interactEntity(client.player, best, Hand.MAIN_HAND);
        }
        client.player.swingHand(Hand.MAIN_HAND);
        return true;
    }

    private boolean useBlock(MinecraftClient client, Data.Step step) {
        if (client.currentScreen != null) return false;
        BlockPos pos = new BlockPos(step.pos[0], step.pos[1], step.pos[2]);
        Vec3d center = Vec3d.ofCenter(pos);
        if (client.player.getEyePos().distanceTo(center) > 5) return false;
        client.player.lookAt(EntityAnchorArgumentType.EntityAnchor.EYES, center);
        client.interactionManager.interactBlock(client.player, Hand.MAIN_HAND,
                new BlockHitResult(center, Direction.valueOf(step.side), pos, false));
        client.player.swingHand(Hand.MAIN_HAND);
        return true;
    }

    private boolean click(MinecraftClient client, Data.Step step) {
        ScreenHandler handler = client.player.currentScreenHandler;
        if (step.container && handler == client.player.playerScreenHandler) {
            problem = "o menu da loja não está aberto";
            return false;
        }
        int slot = step.slot;
        if (slot >= handler.slots.size()) {
            problem = "o menu aberto é menor que o gravado (slot " + slot + ")";
            return false;
        }

        if (slot >= 0 && !step.text.isEmpty() && !itemKey(handler.slots.get(slot).getStack()).equals(step.text)) {
            if (step.inventory) {
                // Item para vender: procura outra pilha igual no inventário
                slot = -1;
                for (Slot s : handler.slots) {
                    if (s.inventory instanceof PlayerInventory && itemKey(s.getStack()).equals(step.text)) {
                        slot = s.id;
                        break;
                    }
                }
                if (slot < 0) {
                    if (waited > 40) stop("acabaram os itens para vender");
                    return false;
                }
            } else {
                // Botão do menu: ignora números que mudam (preço, saldo, quantidade)
                String found = itemKey(handler.slots.get(slot).getStack());
                if (!plain(found).equals(plain(step.text))) {
                    // pode ter mudado de lugar dentro do menu
                    int other = -1;
                    for (Slot c : handler.slots) {
                        if (!(c.inventory instanceof PlayerInventory) && plain(itemKey(c.getStack())).equals(plain(step.text))) {
                            other = c.id;
                            break;
                        }
                    }
                    String type = step.text.split("\\|", 2)[0] + "|";
                    if (waited >= 20 && other >= 0) {
                        slot = other;
                    } else if (waited < 60 || !found.startsWith(type)) {
                        problem = "esperava [" + step.text + "] no slot " + slot + ", achei [" + found + "]";
                        return false;
                    }
                }
            }
        }
        client.interactionManager.clickSlot(handler.syncId, slot, step.button,
                SlotActionType.valueOf(step.action), client.player);
        return true;
    }

    private static String plain(String key) {
        return key.replaceAll("[0-9][0-9.,]*", "#");
    }

    private static String itemKey(ItemStack stack) {
        if (stack.isEmpty()) return "";
        Text name = stack.get(DataComponentTypes.CUSTOM_NAME);
        return Registries.ITEM.getId(stack.getItem()) + "|" + (name == null ? "" : name.getString());
    }

    private static String entityKey(Entity entity) {
        return Registries.ENTITY_TYPE.getId(entity.getType()) + "|" + entity.getName().getString();
    }

    public static void say(String message) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) client.player.sendMessage(Text.literal("[Macro] " + message), false);
    }
}
