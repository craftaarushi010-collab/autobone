package com.example;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.lwjgl.glfw.GLFW;

public class ExampleModClient implements ClientModInitializer {

    static final String CATEGORY_NAME = "mob drop";
    static final String ITEM_NAME     = "bone";
    static final String BUY_BUTTON    = "buy";
    static final int    TARGET_BONES  = 36 * 64;
    static final int    DELAY_TICKS   = 5;

    enum State { IDLE, OPEN_SHOP, CLICK_CATEGORY, CLICK_ITEM, BUY, DROP }

    static State state = State.IDLE;
    static int wait = 0, tries = 0, dropSlot = 9;
    static KeyBinding toggleKey;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.autobone.toggle", GLFW.GLFW_KEY_R, KeyBinding.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(ExampleModClient::tick);
    }

    static void tick(MinecraftClient mc) {
        while (toggleKey.wasPressed()) {
            state = (state == State.IDLE) ? State.OPEN_SHOP : State.IDLE;
            wait = 0; tries = 0; dropSlot = 9;
        }
        if (state == State.IDLE || mc.player == null) return;
        if (wait-- > 0) return;

        switch (state) {
            case OPEN_SHOP -> {
                mc.player.networkHandler.sendChatCommand("shop");
                state = State.CLICK_CATEGORY; wait = 20; tries = 0;
            }
            case CLICK_CATEGORY -> {
                if (clickByName(mc, CATEGORY_NAME)) { state = State.CLICK_ITEM; wait = DELAY_TICKS; tries = 0; }
                else if (++tries > 40) state = State.IDLE;
            }
            case CLICK_ITEM -> {
                if (clickByName(mc, ITEM_NAME)) { state = State.BUY; wait = DELAY_TICKS; tries = 0; }
                else if (++tries > 40) state = State.IDLE;
            }
            case BUY -> {
                if (countBones(mc) >= TARGET_BONES) {
                    mc.player.closeHandledScreen();
                    state = State.DROP; wait = 10; dropSlot = 9;
                    return;
                }
                if (!clickByName(mc, BUY_BUTTON)) clickByName(mc, ITEM_NAME);
                wait = DELAY_TICKS;
                if (++tries > 3000) state = State.IDLE;
            }
            case DROP -> {
                while (dropSlot <= 44) {
                    ItemStack s = mc.player.playerScreenHandler.getSlot(dropSlot).getStack();
                    if (s.isOf(Items.BONE)) {
                        mc.interactionManager.clickSlot(0, dropSlot, 1, SlotActionType.THROW, mc.player);
                        dropSlot++;
                        wait = 2;
                        return;
                    }
                    dropSlot++;
                }
                state = State.IDLE;
            }
            default -> {}
        }
    }

    static boolean clickByName(MinecraftClient mc, String name) {
        if (!(mc.currentScreen instanceof HandledScreen<?> hs)) return false;
        for (Slot s : hs.getScreenHandler().slots) {
            if (s.inventory instanceof PlayerInventory) continue;
            ItemStack st = s.getStack();
            if (!st.isEmpty() && st.getName().getString().toLowerCase().contains(name)) {
                mc.interactionManager.clickSlot(hs.getScreenHandler().syncId, s.id, 0,
                        SlotActionType.PICKUP, mc.player);
                return true;
            }
        }
        return false;
    }

    static int countBones(MinecraftClient mc) {
        int total = 0;
        for (int i = 9; i <= 44; i++) {
            ItemStack s = mc.player.playerScreenHandler.getSlot(i).getStack();
            if (s.isOf(Items.BONE)) total += s.getCount();
        }
        return total;
    }
}
