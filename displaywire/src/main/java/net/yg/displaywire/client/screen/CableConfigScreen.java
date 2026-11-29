package net.yg.displaywire.client.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.yg.displaywire.api.field.BlockFieldProviders;
import net.yg.displaywire.cable.CableEntry;
import net.yg.displaywire.compat.create.SourceOptions;
import net.yg.displaywire.network.CableApplyConfigPacket;
import net.yg.displaywire.network.CableConfigRequestPacket;
import net.yg.displaywire.network.CableConfigStatePacket;
import net.yg.displaywire.network.ConfigExtra;

/**
 * 线缆「数据链」管理面板，照 Create 列车时刻表的编辑器风格（浅灰外框 + 深色网格 + 黄铜竖线 + 底部工具条）。
 *
 * <p><b>分两页</b>，避免一页塞满：
 * <ul>
 *   <li><b>列表页</b>：只列出这条链上的数据项，配 [+] 新建、⇧⇩ 调序、✔ 应用；点条目进入编辑页</li>
 *   <li><b>编辑页</b>：只编辑当前条目的 信息类型 / 前缀 / 显示行 / 源选项，← 返回列表</li>
 * </ul>
 */
public class CableConfigScreen extends Screen {

    private enum Page {
        LIST,
        EDIT
    }

    private static final int PANEL_W = 348;
    private static final int PANEL_H = 208;

    private static final int FRAME = 0xFFC6C6C6;
    private static final int FRAME_HI = 0xFFE9E9E9;
    private static final int FRAME_DARK = 0xFF8A8A8A;
    private static final int CONTENT = 0xFF2B2B2B;
    private static final int GRID = 0xFF333333;
    private static final int TITLE_TEXT = 0xFF3E3E3E;
    private static final int BRASS = 0xFFC8A24A;
    private static final int BTN_GREEN = 0xFF2FA84F;
    private static final int BTN_FACE = 0xFFB0B0B0;
    private static final int BTN_WHITE = 0xFFE8E8E8;
    private static final int SELECT_ROW = 0x50FFFFFF;
    private static final int TEXT = 0xFFE8E8E8;
    private static final int TEXT_DIM = 0xFF9C9C9C;
    private static final int TEXT_FIELD = 0xFF1E1E1E;
    private static final int BAD = 0xFFFF8A8A;

    private static final int ROW_H = 18;
    private static final int MAX_VISIBLE = 4;

    private final BlockPos anchor;
    private CableConfigStatePacket state;

    private final List<CableEntry> entries = new ArrayList<>();
    private int selected;
    private Page page = Page.LIST;
    private boolean dropdownOpen;
    private EditBox prefixBox;

    private int left;
    private int top;
    private int right;
    private int bottom;
    private int contentTop;
    private int contentBottom;
    private int listTop;
    private int plusX;
    private int plusY;
    private int fieldTypeY;
    private int fieldPrefixY;
    private int fieldLineY;
    private int optionRowY;
    private int toolTop;
    private int dropdownX;
    private int dropdownY;
    private int dropdownW;
    private boolean menuOpen;
    private int menuX;
    private int menuY;
    private int menuRow;
    private static final int MENU_W = 72;
    private static final int MENU_ROW_H = 14;
    private final List<Integer> dropdownRowY = new ArrayList<>();

    public CableConfigScreen(final BlockPos anchor) {
        super(Component.translatable("displaywire.config.title"));
        this.anchor = anchor;
    }

    public BlockPos anchor() {
        return anchor;
    }

    @Override
    protected void init() {
        this.left = (this.width - PANEL_W) / 2;
        this.top = (this.height - PANEL_H) / 2;
        this.right = left + PANEL_W;
        this.bottom = top + PANEL_H;

        prefixBox = new EditBox(this.font, left + 92, top + 104, 200, 14,
            Component.translatable("displaywire.config.prefix"));
        prefixBox.setMaxLength(32);
        prefixBox.setHint(Component.translatable("displaywire.config.prefix"));
        prefixBox.setVisible(false);
        addRenderableWidget(prefixBox);

        PacketDistributor.sendToServer(new CableConfigRequestPacket(anchor));
    }

    public void apply(final CableConfigStatePacket incoming) {
        this.state = incoming;
        // 必须无条件覆盖：空列表代表「这个源还没有数据项」，
        // 若沿用旧列表就会显示上一条数据链（表现为串台）
        final List<CableEntry> incomingEntries = CableEntry.unwrap(incoming.extra().entries());
        this.entries.clear();
        this.entries.addAll(incomingEntries);
        this.selected = Math.max(0, Math.min(this.selected, this.entries.size() - 1));
        syncPrefixBox();
    }

    // ------------------------------------------------------------------ 数据辅助

    private CableEntry current() {
        if (entries.isEmpty()) {
            return CableEntry.EMPTY;
        }
        return entries.get(Math.min(selected, entries.size() - 1));
    }

    private void replaceCurrent(final CableEntry entry) {
        if (entries.isEmpty()) {
            return;
        }
        entries.set(Math.min(selected, entries.size() - 1), entry);
    }

    private void syncPrefixBox() {
        if (prefixBox != null) {
            prefixBox.setValue(current().prefix());
            prefixBox.setVisible(page == Page.EDIT);
        }
    }

    private List<String> names() {
        return state == null ? BlockFieldProviders.CHANNEL_ORDER : state.channelNames();
    }

    private ConfigExtra extra() {
        return state == null ? ConfigExtra.NONE : state.extra();
    }

    private List<String> optionParts() {
        return SourceOptions.decode(SourceOptions.encode(current().channel(), Math.max(0, current().option())));
    }

    private boolean hasOptions() {
        return optionParts().size() > 2;
    }

    private Component optionName(final int index) {
        final List<String> parts = optionParts();
        if (parts.size() <= 2) {
            return Component.empty();
        }
        final String langRoot = parts.get(1);
        final int count = parts.size() - 2;
        final String key = parts.get(2 + Math.floorMod(index, count));
        if (langRoot.startsWith(SourceOptions.LITERAL_MARKER)) {
            return Component.literal(key);
        }
        // langRoot 已是完整前缀（create. / simulated. / aeronautics.）
        return Component.translatable(langRoot + "." + key);
    }

    private int maxRows() {
        return Math.max(1, extra().maxRows());
    }

    // ------------------------------------------------------------------ 渲染

    @Override
    public void render(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTick) {
        g.fill(0, 0, this.width, this.height, 0x60000000);

        g.fill(left - 1, top - 1, right + 1, bottom + 1, FRAME_DARK);
        g.fill(left, top, right, bottom, FRAME);
        g.fill(left, top, right, top + 18, FRAME_HI);
        g.fill(left, top + 17, right, top + 18, FRAME_DARK);

        final Component title = page == Page.LIST
            ? this.title
            : Component.translatable("displaywire.config.editing", selected + 1);
        g.drawCenteredString(this.font, title, (left + right) / 2, top + 5, TITLE_TEXT);

        contentTop = top + 19;
        contentBottom = bottom - 28;
        g.fill(left + 2, contentTop, right - 2, contentBottom, CONTENT);
        for (int x = left + 2; x < right - 2; x += 12) {
            g.fill(x, contentTop, x + 1, contentBottom, GRID);
        }
        for (int y = contentTop; y < contentBottom; y += 12) {
            g.fill(left + 2, y, right - 2, y + 1, GRID);
        }

        final int railX = left + 12;
        g.fill(railX, contentTop + 4, railX + 2, contentBottom - 4, BRASS);
        g.fill(railX - 2, contentTop + 8, railX + 4, contentTop + 12, BRASS);

        if (page == Page.LIST) {
            renderListPage(g);
        } else {
            renderEditPage(g, mouseX, mouseY, partialTick);
        }

        toolTop = bottom - 26;
        g.fill(left, toolTop, right, bottom, FRAME);
        g.fill(left, toolTop, right, toolTop + 1, FRAME_DARK);

        if (page == Page.LIST) {
            drawSquareButton(g, left + 8, toolTop + 4, 18, BTN_GREEN, "+", 0xFFFFFFFF);
            drawSquareButton(g, left + 32, toolTop + 4, 18, BTN_FACE, "⇧", TITLE_TEXT);
            drawSquareButton(g, left + 54, toolTop + 4, 18, BTN_FACE, "⇩", TITLE_TEXT);
            // 删除选中的数据项（删光才断开整条链）
            drawSquareButton(g, right - 58, toolTop + 4, 18, 0xFFC05050, "✕", 0xFFFFFFFF);
        } else {
            drawWideButton(g, left + 8, toolTop + 5, 76, Component.translatable("displaywire.config.back").getString());
        }
        drawConfirmButton(g, right - 30, toolTop + 4, extra().linked() && !entries.isEmpty());

        if (dropdownOpen) {
            renderDropdown(g);
        }
        if (menuOpen) {
            renderContextMenu(g);
        }
    }

    private void renderListPage(final GuiGraphics g) {
        g.renderItem(icon(anchor), left + 20, contentTop + 4);
        g.drawString(this.font,
            state == null ? Component.translatable("displaywire.config.loading")
                : Component.literal(state.sourceName()),
            left + 40, contentTop + 10, TEXT, false);

        plusX = right - 26;
        plusY = contentTop + 3;
        drawSquareButton(g, plusX, plusY, 18, FRAME, "+", TITLE_TEXT);

        listTop = contentTop + 26;
        if (entries.isEmpty()) {
            g.drawString(this.font, Component.translatable("displaywire.config.no_entries"),
                left + 20, listTop + 4, TEXT_DIM, false);
        }
        for (int i = 0; i < Math.min(entries.size(), MAX_VISIBLE); i++) {
            final int rowY = listTop + i * ROW_H;
            if (i == selected) {
                g.fill(left + 18, rowY, right - 18, rowY + ROW_H - 2, SELECT_ROW);
            }
            final CableEntry entry = entries.get(i);
            g.drawString(this.font, (i + 1) + ".", left + 22, rowY + 5, TEXT_DIM, false);
            g.drawString(this.font, labelFor(entry.channel()), left + 40, rowY + 5,
                i == selected ? TEXT : TEXT_DIM, false);
            if (!entry.prefix().isEmpty()) {
                g.drawString(this.font, "\"" + entry.prefix() + "\"", left + 156, rowY + 5, 0xFFB8D8A0, false);
            }
            final String lineText = Component.translatable("displaywire.config.line", entry.line() + 1).getString();
            g.drawString(this.font, lineText, right - 26 - this.font.width(lineText), rowY + 5, TEXT_DIM, false);
            g.drawString(this.font, "›", right - 20, rowY + 5, TEXT_DIM, false);
        }

        final ConfigExtra extra = extra();
        final int targetY = contentBottom - 18;
        if (extra.linked()) {
            g.renderItem(icon(extra.target()), left + 20, targetY);
            g.drawString(this.font, Component.literal(extra.targetName()), left + 40, targetY + 5, 0xFFB8D8A0, false);
        } else {
            g.drawString(this.font, Component.translatable("displaywire.config.no_link"),
                left + 20, targetY + 5, BAD, false);
        }
    }

    private void renderEditPage(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTick) {
        fieldTypeY = contentTop + 8;
        g.drawString(this.font, Component.translatable("displaywire.config.source"),
            left + 20, fieldTypeY + 4, TEXT_DIM, false);
        drawField(g, left + 92, fieldTypeY, PANEL_W - 116, labelFor(current().channel()));

        fieldPrefixY = fieldTypeY + 22;
        g.drawString(this.font, Component.translatable("displaywire.config.prefix"),
            left + 20, fieldPrefixY + 4, TEXT_DIM, false);
        if (prefixBox != null && prefixBox.visible) {
            prefixBox.setX(left + 92);
            prefixBox.setY(fieldPrefixY - 1);
            prefixBox.setWidth(PANEL_W - 116);
            prefixBox.render(g, mouseX, mouseY, partialTick);
        }

        fieldLineY = fieldPrefixY + 22;
        g.drawString(this.font, Component.translatable("displaywire.config.row"),
            left + 20, fieldLineY + 4, TEXT_DIM, false);
        if (maxRows() > 1) {
            g.fill(left + 92, fieldLineY - 1, right - 24, fieldLineY + 15, FRAME_DARK);
            g.fill(left + 93, fieldLineY, right - 25, fieldLineY + 14, TEXT_FIELD);
            g.drawString(this.font, "◀", left + 96, fieldLineY + 4, TEXT, false);
            g.drawString(this.font, "▶", right - 32, fieldLineY + 4, TEXT, false);
            final Component lineText = Component.translatable("displaywire.config.line", current().line() + 1);
            g.drawString(this.font, lineText,
                left + 92 + (PANEL_W - 116) / 2 - this.font.width(lineText) / 2, fieldLineY + 4, TEXT, false);
        } else {
            g.drawString(this.font, Component.translatable("displaywire.config.single_line"),
                left + 96, fieldLineY + 4, TEXT_DIM, false);
        }

        // 该源自带的配置项（航空学传感器、容器存量等）
        optionRowY = fieldLineY + 22;
        if (hasOptions()) {
            g.drawString(this.font, Component.translatable("displaywire.config.option"),
                left + 20, optionRowY + 4, TEXT_DIM, false);
            g.fill(left + 92, optionRowY - 1, right - 24, optionRowY + 15, FRAME_DARK);
            g.fill(left + 93, optionRowY, right - 25, optionRowY + 14, TEXT_FIELD);
            g.drawString(this.font, "◀", left + 96, optionRowY + 4, TEXT, false);
            g.drawString(this.font, "▶", right - 32, optionRowY + 4, TEXT, false);
            final Component optionText = optionName(current().option());
            g.drawString(this.font, optionText,
                left + 93 + (PANEL_W - 117) / 2 - this.font.width(optionText) / 2, optionRowY + 4, TEXT, false);
        }
    }

    private void renderDropdown(final GuiGraphics g) {
        dropdownRowY.clear();
        final List<String> names = names();
        int y = dropdownY;
        g.fill(dropdownX, y, dropdownX + dropdownW, y + 13, 0xFF120F14);
        g.drawString(this.font, Component.translatable("displaywire.config.pick_option"),
            dropdownX + 4, y + 3, 0xFF9FD3FF, false);
        y += 13;
        for (final String name : names) {
            final boolean active = name.equals(current().channel());
            g.fill(dropdownX, y, dropdownX + dropdownW, y + 12, active ? SELECT_ROW : 0xFF120F14);
            g.drawString(this.font, (active ? "→ " : "  ") + labelFor(name).getString(),
                dropdownX + 4, y + 2, active ? 0xFFFFFFFF : 0xFFCFCFD8, false);
            dropdownRowY.add(y);
            y += 12;
        }
        g.fill(dropdownX - 1, dropdownY - 1, dropdownX + dropdownW + 1, dropdownY, 0xFFE8E8F0);
        g.fill(dropdownX - 1, y, dropdownX + dropdownW + 1, y + 1, 0xFFE8E8F0);
    }

    /**
     * 列表页右键条目的菜单（Edit / Delete）。
     *
     * <p>曾经只把 {@code menuOpen} 置真却从不绘制，右键看着毫无反应，紧接着的左键还会落在
     * 不可见的菜单坐标上直接删条目（#16）。绘制与命中都只认 {@code menuX/menuY/menuRow} 这一份状态。
     */
    private void renderContextMenu(final GuiGraphics g) {
        final int height = 2 * MENU_ROW_H;
        g.fill(menuX - 1, menuY - 1, menuX + MENU_W + 1, menuY + height + 1, 0xFFE8E8F0);
        g.fill(menuX, menuY, menuX + MENU_W, menuY + height, 0xFF120F14);
        g.fill(menuX, menuY + MENU_ROW_H, menuX + MENU_W, menuY + MENU_ROW_H + 1, 0xFF3A3540);
        g.drawString(this.font, Component.translatable("displaywire.config.menu_edit").getString(),
            menuX + 6, menuY + 3, 0xFFFFFFFF, false);
        g.drawString(this.font, Component.translatable("displaywire.config.menu_delete").getString(),
            menuX + 6, menuY + MENU_ROW_H + 3, 0xFFFF9A9A, false);
    }

    private void drawSquareButton(final GuiGraphics g, final int x, final int y, final int size,
                                  final int color, final String glyph, final int glyphColor) {
        g.fill(x, y, x + size, y + size, FRAME_DARK);
        g.fill(x + 1, y + 1, x + size - 1, y + size - 1, color);
        g.drawString(this.font, glyph, x + (size - this.font.width(glyph)) / 2, y + 5, glyphColor, false);
    }

    private void drawWideButton(final GuiGraphics g, final int x, final int y, final int w, final String text) {
        g.fill(x, y - 1, x + w, y + 15, FRAME_DARK);
        g.fill(x + 1, y, x + w - 1, y + 14, BTN_FACE);
        g.drawString(this.font, text, x + (w - this.font.width(text)) / 2, y + 4, TITLE_TEXT, false);
    }

    private void drawConfirmButton(final GuiGraphics g, final int x, final int y, final boolean enabled) {
        g.fill(x, y, x + 18, y + 18, FRAME_DARK);
        g.fill(x + 1, y + 1, x + 17, y + 17, enabled ? BTN_WHITE : 0xFF9A9A9A);
        g.fill(x + 18, y + 4, x + 24, y + 14, enabled ? BTN_WHITE : 0xFF9A9A9A);
        g.drawString(this.font, "✔", x + 4, y + 5, enabled ? 0xFF3E7A3E : 0xFF5C5C5C, false);
    }

    private void drawField(final GuiGraphics g, final int x, final int y, final int w, final Component text) {
        g.fill(x, y - 1, x + w, y + 15, FRAME_DARK);
        g.fill(x + 1, y, x + w - 1, y + 14, TEXT_FIELD);
        g.drawString(this.font, text, x + 5, y + 4, TEXT, false);
        dropdownX = x;
        dropdownY = y + 15;
        dropdownW = w;
    }

    private ItemStack icon(final BlockPos pos) {
        if (this.minecraft == null || this.minecraft.level == null || pos.equals(BlockPos.ZERO)) {
            return ItemStack.EMPTY;
        }
        return this.minecraft.level.getBlockState(pos).getBlock().asItem().getDefaultInstance();
    }

    private static Component labelFor(final String id) {
        if (id == null || id.isEmpty()) {
            return Component.translatable("displaywire.config.pick_option");
        }
        if (id.startsWith("displaywire:")) {
            return Component.translatable("displaywire.field." + id.substring("displaywire:".length()));
        }
        try {
            final com.simibubi.create.api.behaviour.display.DisplaySource source =
                com.simibubi.create.api.behaviour.display.DisplaySource.get(
                    net.minecraft.resources.ResourceLocation.tryParse(id));
            if (source != null) {
                return source.getName();
            }
        } catch (final Throwable ignored) {
            // 落到 id
        }
        return Component.literal(id);
    }

    // ------------------------------------------------------------------ 交互

    @Override
    public boolean mouseClicked(final double mouseX, final double mouseY, final int button) {
        if (dropdownOpen) {
            for (int i = 0; i < dropdownRowY.size(); i++) {
                final int y = dropdownRowY.get(i);
                if (mouseX >= dropdownX && mouseX <= dropdownX + dropdownW && mouseY >= y && mouseY <= y + 12) {
                    pickChannel(names().get(i));
                    closeDropdown();
                    return true;
                }
            }
            closeDropdown();
            return true;
        }

        if (menuOpen) {
            if (inBox(mouseX, mouseY, menuX, menuY, MENU_W, MENU_ROW_H)) {
                editEntry(menuRow);
                menuOpen = false;
                return true;
            }
            if (inBox(mouseX, mouseY, menuX, menuY + MENU_ROW_H, MENU_W, MENU_ROW_H)) {
                deleteEntryAt(menuRow);
                menuOpen = false;
                return true;
            }
            menuOpen = false;
            return true;
        }

        if (page == Page.LIST) {
            // 右键条目 → 弹出菜单
            if (button == 1 && mouseY >= listTop && mouseY < listTop + MAX_VISIBLE * ROW_H) {
                final int index = (int) ((mouseY - listTop) / ROW_H);
                if (index >= 0 && index < Math.min(entries.size(), MAX_VISIBLE)) {
                    selected = index;
                    menuRow = index;
                    menuOpen = true;
                    menuX = (int) Math.max(left + 2, Math.min(mouseX, right - MENU_W - 6));
                    menuY = (int) Math.max(contentTop + 2, Math.min(mouseY, bottom - 2 * MENU_ROW_H - 30));
                    return true;
                }
            }
            // 点条目 → 进编辑页
            if (mouseY >= listTop && mouseY < listTop + MAX_VISIBLE * ROW_H) {
                final int index = (int) ((mouseY - listTop) / ROW_H);
                if (index >= 0 && index < Math.min(entries.size(), MAX_VISIBLE)) {
                    selected = index;
                    page = Page.EDIT;
                    syncPrefixBox();
                    return true;
                }
            }
            if (inBox(mouseX, mouseY, plusX, plusY, 18, 18)) {
                addEntry();
                page = Page.EDIT;
                syncPrefixBox();
                return true;
            }
            if (mouseY >= toolTop) {
                if (inBox(mouseX, mouseY, left + 8, toolTop + 4, 18, 18)) {
                    addEntry();
                    page = Page.EDIT;
                    syncPrefixBox();
                    return true;
                }
                if (inBox(mouseX, mouseY, right - 58, toolTop + 4, 18, 18)) {
                    removeSelectedEntry();
                    return true;
                }
                if (inBox(mouseX, mouseY, left + 32, toolTop + 4, 18, 18)) {
                    moveEntry(-1);
                    return true;
                }
                if (inBox(mouseX, mouseY, left + 54, toolTop + 4, 18, 18)) {
                    moveEntry(1);
                    return true;
                }
                if (inBox(mouseX, mouseY, right - 30, toolTop + 4, 24, 18)) {
                    confirm();
                    return true;
                }
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        // 编辑页
        if (mouseY >= fieldTypeY - 1 && mouseY <= fieldTypeY + 15
            && mouseX >= left + 92 && mouseX <= right - 24) {
            dropdownOpen = true;
            // 下拉会盖住下一行的前缀输入框，展开期间隐藏它，避免两者叠在一起
            if (prefixBox != null) {
                prefixBox.setVisible(false);
            }
            return true;
        }
        if (maxRows() > 1 && mouseY >= fieldLineY - 1 && mouseY <= fieldLineY + 15) {
            if (mouseX >= left + 92 && mouseX <= left + 110) {
                changeLine(-1);
                return true;
            }
            if (mouseX >= right - 40 && mouseX <= right - 22) {
                changeLine(1);
                return true;
            }
        }
        if (hasOptions() && mouseY >= optionRowY - 1 && mouseY <= optionRowY + 15) {
            if (mouseX >= left + 92 && mouseX <= left + 110) {
                changeOption(-1);
                return true;
            }
            if (mouseX >= right - 40 && mouseX <= right - 22) {
                changeOption(1);
                return true;
            }
        }
        if (mouseY >= toolTop) {
            if (inBox(mouseX, mouseY, left + 8, toolTop + 5, 76, 16)) {
                page = Page.LIST;
                syncPrefixBox();
                return true;
            }
            if (inBox(mouseX, mouseY, right - 30, toolTop + 4, 24, 18)) {
                confirm();
                return true;
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void closeDropdown() {
        dropdownOpen = false;
        if (prefixBox != null) {
            prefixBox.setVisible(page == Page.EDIT);
        }
    }

    private static boolean inBox(final double mx, final double my, final int x, final int y, final int w, final int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private void addEntry() {
        final String channel = names().isEmpty() ? "displaywire:name" : names().get(0);
        int line = 0;
        for (int candidate = 0; candidate < maxRows(); candidate++) {
            boolean used = false;
            for (final CableEntry entry : entries) {
                if (entry.line() == candidate) {
                    used = true;
                    break;
                }
            }
            if (!used) {
                line = candidate;
                break;
            }
        }
        entries.add(new CableEntry(channel, line, "", -1));
        selected = entries.size() - 1;
        syncPrefixBox();
    }

    private void editEntry(final int index) {
        if (index < 0 || index >= entries.size()) {
            return;
        }
        selected = index;
        page = Page.EDIT;
        syncPrefixBox();
    }

    private void deleteEntryAt(final int index) {
        if (index < 0 || index >= entries.size()) {
            return;
        }
        selected = index;
        removeSelectedEntry();
    }

    /** 删除选中的那一条数据项；删光时整条链也就没意义了，顺手断开。 */
    private void removeSelectedEntry() {
        if (entries.isEmpty()) {
            return;
        }
        entries.remove(Math.min(selected, entries.size() - 1));
        if (entries.isEmpty()) {
            if (extra().linked()) {
                PacketDistributor.sendToServer(new net.yg.displaywire.network.CableUnlinkPacket(
                    anchor, "", extra().target(), net.minecraft.core.Direction.UP));
            }
            onClose();
            return;
        }
        selected = Math.max(0, Math.min(selected, entries.size() - 1));
        syncPrefixBox();
    }

    private void moveEntry(final int delta) {
        if (entries.isEmpty()) {
            return;
        }
        final int from = Math.min(selected, entries.size() - 1);
        final int to = from + delta;
        if (to < 0 || to >= entries.size()) {
            return;
        }
        final CableEntry moved = entries.remove(from);
        entries.add(to, moved);
        selected = to;
        syncPrefixBox();
    }

    private void pickChannel(final String name) {
        replaceCurrent(current().withChannel(name).withOption(0));
    }

    private void changeLine(final int delta) {
        final int max = maxRows();
        final int target = Math.floorMod(current().line() + delta, max);
        final int self = Math.min(selected, entries.size() - 1);
        // 目标行已被别的条目占用时交换行号：同一行只能由一个条目负责，否则两者会互相覆盖
        for (int i = 0; i < entries.size(); i++) {
            if (i != self && entries.get(i).line() == target) {
                final int mine = current().line();
                entries.set(i, entries.get(i).withLine(mine));
                break;
            }
        }
        replaceCurrent(current().withLine(target));
    }

    private void changeOption(final int delta) {
        final int count = Math.max(1, optionParts().size() - 2);
        replaceCurrent(current().withOption(Math.floorMod(current().option() + delta, count)));
    }

    private void confirm() {
        if (!extra().linked() || entries.isEmpty()) {
            return;
        }
        if (prefixBox != null) {
            replaceCurrent(current().withPrefix(prefixBox.getValue()));
        }
        PacketDistributor.sendToServer(new CableApplyConfigPacket(anchor, extra().target(), CableEntry.wrap(entries)));
        onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
