package com.woxayz.handsonpenchant.client;

import java.util.ArrayList;
import java.util.List;

import archives.tater.penchant.client.gui.widget.EnchantmentSlotWidget;
import archives.tater.penchant.menu.PenchantmentMenu;
import archives.tater.penchant.network.EnchantPayload;
import archives.tater.penchant.util.PenchantmentHelper;

import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import com.pockyl.diegesis.api.client.NodeView;
import com.pockyl.diegesis.api.client.ScreenOverlay;
import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.event.SceneEvent;
import com.pockyl.diegesis.api.scene.Visual;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.core.BlockPos;

import org.joml.Vector3f;

/**
 * Penchant's offers, drawn as circles around the table. The item and the ingredient are real menu slots.
 * A click on an offer sends Penchant's own enchant packet.
 */
public final class EnchantingBehavior implements StationBehavior {
    static final int OFFERS = 12;
    private static final int RED = 0xFFFF5555;
    private static final int GRAY = 0xFFB7B7B7;
    private static final int GHOST_BOOK = 0x73F3E6C8;
    private static final float OFFER_SCALE = 0.22f;
    /** Lapis sits at [4.6, 12.02, 3.6]. The ghost book lies on the cloth past it. */
    private static final float BOOK_SHIFT_X = -2.8f;
    private static final float BOOK_SHIFT_Z = 2.6f;
    private static final Visual ENCHANTED_BOOK = Visual.ofItem(Items.ENCHANTED_BOOK).withAnchor(new Vector3f(8.0f, 8.0f, 8.0f));
    private static final Visual PLAIN_BOOK = Visual.ofItem(Items.BOOK).withAnchor(new Vector3f(8.0f, 8.0f, 8.0f));

    private final List<EnchantmentSlotWidget> rules = new ArrayList<>();
    private final List<Holder<Enchantment>> chosen = new ArrayList<>();
    private final List<Boolean> locked = new ArrayList<>();
    private final List<Component> tips = new ArrayList<>();
    private int fingerprint = Integer.MIN_VALUE;
    private boolean overlay;
    private BlockPos table = BlockPos.ZERO;

    @Override
    public void onOpen(StationView view) {
        table = view.pos();
        if (overlay) return;
        overlay = true;
        view.showOverlay(new Status());
    }

    @Override
    public void tick(StationView view) {
        PenchantmentMenu menu = menu(view);
        if (menu == null) return;
        refresh(view, menu);
        placeIngredient(view, menu);
    }

    @Override
    public void onEvent(StationView view, SceneEvent event) {
        if (!(event instanceof SceneEvent.Click click) || click.button() != 0) return;
        int offer = offerIndex(click.node());
        if (offer >= 0) {
            press(offer);
            return;
        }
        if ("book_rune".equals(click.node())) clickIngredient(view);
    }

    @Override
    public boolean onItemClick(StationView view, String node, ItemStack stack, int button, boolean shift) {
        if (!"book_rune".equals(node) || button != 0) return false;
        PenchantmentMenu menu = menu(view);
        if (menu == null || !grindstone(view, menu)) return true;
        if (!stack.isEmpty() && !PenchantmentMenu.isDisenchantingIngredient(stack)) return true;
        clickIngredient(view);
        return true;
    }

    private void refresh(StationView view, PenchantmentMenu menu) {
        int next = fingerprint(menu);
        if (next != fingerprint) {
            fingerprint = next;
            rules.clear();
            chosen.clear();
            locked.clear();
            tips.clear();
            if (menu.isEnchanting() || menu.isDisenchanting()) {
                var minecraft = Minecraft.getInstance();
                boolean creative = minecraft.player != null && minecraft.player.isCreative();
                var registries = minecraft.level == null ? null : minecraft.level.registryAccess();
                boolean disenchanting = menu.isDisenchanting();
                ItemStack stack = disenchanting ? menu.getIngredientStack() : menu.getEnchantingStack();
                for (Holder<Enchantment> enchantment : menu.getDisplayedEnchantments()) {
                    if (!disenchanting && PenchantmentHelper.hasEnchantment(menu.getEnchantingStack(), enchantment)) continue;
                    var incompatible = incompatible(stack, enchantment, registries);
                    boolean unknown = !creative && !disenchanting && !menu.isAvailable(enchantment);
                    locked.add(unknown);
                    tips.add(unknown ? hiddenName(enchantment) : null);
                    chosen.add(enchantment);
                    rules.add(disenchanting
                            ? new EnchantmentSlotWidget(0, 0, enchantment, incompatible, !PenchantmentHelper.hasEnchantment(menu.getIngredientStack(), enchantment), creative || PenchantmentHelper.getBookRequirement(enchantment) <= menu.getBookCount())
                            : new EnchantmentSlotWidget(0, 0, enchantment, incompatible,
                                    registries != null && PenchantmentHelper.canEnchant(stack, enchantment, registries),
                                    PenchantmentHelper.hasEnchantment(stack, enchantment),
                                    creative || !menu.getIngredientStack().isEmpty(),
                                    creative || PenchantmentHelper.getBookRequirement(enchantment) <= menu.getBookCount(),
                                    creative || PenchantmentHelper.getXpLevelCost(enchantment) <= menu.getPlayerXp(),
                                    creative || menu.isAvailable(enchantment)));
                    if (rules.size() == OFFERS) break;
                }
            }
        }
        for (int i = 0; i < OFFERS; i++) {
            NodeView node = view.node("offer_" + i).orElse(null);
            if (node == null) continue;
            boolean shown = i < rules.size();
            node.setVisible(shown);
            if (!shown) continue;
            EnchantmentSlotWidget rule = rules.get(i);
            boolean unknown = locked.get(i);
            node.scaleTo(OFFER_SCALE, 0.0f);
            node.setVisual(unknown || !rule.active ? PLAIN_BOOK : ENCHANTED_BOOK);
            node.setTint(unknown ? GRAY : rule.active ? -1 : RED);
            Component hidden = tips.get(i);
            node.setTooltip(hidden != null ? hidden : rule.getMessage());
            double span = Math.PI * 0.9;
            double angle = rules.size() <= 1 ? Math.PI / 2 : Math.PI / 2 - span / 2 + span * i / (rules.size() - 1);
            node.moveTo((float) (Math.cos(angle) * 6.0), 0.0f, (float) (Math.sin(angle) * 6.0), 0.0f);
        }
    }

    private void placeIngredient(StationView view, PenchantmentMenu menu) {
        NodeView lapis = view.node(HandsOnPenchantClient.LAPIS).orElse(null);
        NodeView book = view.node("book_rune").orElse(null);
        ItemStack ingredient = menu.getIngredientStack();
        boolean bookItem = PenchantmentMenu.isDisenchantingIngredient(ingredient);
        if (lapis != null) lapis.moveTo(bookItem ? BOOK_SHIFT_X : 0.0f, 0.0f, bookItem ? BOOK_SHIFT_Z : 0.0f, 0.15f);
        if (book != null) {
            boolean marker = grindstone(view, menu) && ingredient.isEmpty();
            book.setVisible(marker);
            if (marker) {
                book.setTint(GHOST_BOOK);
                book.setTooltip(Component.translatable("handsonpenchant.book_slot"));
            }
        }
    }

    private void press(int offer) {
        if (offer < 0 || offer >= rules.size() || !rules.get(offer).active) return;
        ClientPacketDistributor.sendToServer(new EnchantPayload(chosen.get(offer)));
    }

    private static void clickIngredient(StationView view) {
        var access = view.menu();
        if (access != null) access.click(1, 0, ContainerInput.PICKUP);
    }

    private boolean grindstone(StationView view, PenchantmentMenu menu) {
        var level = Minecraft.getInstance().level;
        return level != null && PenchantmentMenu.hasDisenchanter(level, table);
    }

    private static PenchantmentMenu menu(StationView view) {
        return view.menu() != null && view.menu().handle() instanceof PenchantmentMenu penchant ? penchant : null;
    }

    private static Component hiddenName(Holder<Enchantment> enchantment) {
        String name = enchantment.value().description().getString();
        String shown = name.substring(0, name.length() * 2 / 3).trim();
        return Component.literal(shown).withStyle(ChatFormatting.GRAY)
                .append(Component.translatable("widget.penchant.enchantment_slot.tooltip.name_locked"))
                .append("\n")
                .append(Component.translatable("widget.penchant.enchantment_slot.tooltip.locked").withStyle(ChatFormatting.RED));
    }

    private static int offerIndex(String node) {
        if (node == null || !node.startsWith("offer_")) return -1;
        try {
            return Integer.parseInt(node.substring("offer_".length()));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private static int fingerprint(PenchantmentMenu menu) {
        int value = menu.getBookCount() * 31 + menu.getPlayerXp();
        value = value * 31 + (menu.isDisenchanting() ? 1 : 0);
        value = value * 31 + ItemStack.hashItemAndComponents(menu.getEnchantingStack());
        value = value * 31 + ItemStack.hashItemAndComponents(menu.getIngredientStack());
        for (Holder<Enchantment> enchantment : menu.getDisplayedEnchantments()) value = value * 31 + System.identityHashCode(enchantment);
        return value;
    }

    private static List<Holder<Enchantment>> incompatible(ItemStack stack, Holder<Enchantment> enchantment, net.minecraft.core.HolderLookup.Provider registries) {
        if (registries == null || PenchantmentHelper.hasEnchantment(stack, enchantment)) return List.of();
        return PenchantmentHelper.getEnchantments(stack).keySet().stream()
                .filter(other -> !PenchantmentHelper.areCompatible(enchantment, other, stack, registries))
                .toList();
    }

    private final class Status implements ScreenOverlay {
        @Override
        public boolean beside() {
            return true;
        }

        @Override
        public boolean contains(double x, double y) {
            return false;
        }

        @Override
        public void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            var minecraft = Minecraft.getInstance();
            if (minecraft.player == null || !(minecraft.player.containerMenu instanceof PenchantmentMenu menu)) return;
            var font = minecraft.font;
            int y = minecraft.getWindow().getGuiScaledHeight() - 28;
            boolean ready = minecraft.level != null && PenchantmentMenu.hasDisenchanter(minecraft.level, table);
            graphics.text(font, Component.translatable("handsonpenchant.books", menu.getBookCount()), 8, y, 0xFFE7D6FF, true);
            graphics.text(font, Component.translatable(ready ? "handsonpenchant.grindstone.ready" : "handsonpenchant.grindstone.absent"), 8, y + 12, ready ? 0xFF3DFF7A : 0xFFFF3B3B, true);
        }
    }
}
