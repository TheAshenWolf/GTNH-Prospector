package com.gtnhprospector.map;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;

import org.lwjgl.input.Keyboard;

import com.gtnewhorizons.navigator.api.NavigatorApi;
import com.gtnewhorizons.navigator.api.model.steps.UniversalInteractableStep;
import com.gtnewhorizons.navigator.api.util.DrawUtils;
import com.gtnhprospector.ProspectorConstants;
import com.gtnhprospector.guess.GuessState;
import com.gtnhprospector.guess.VeinGuess;
import com.gtnhprospector.guess.VeinGuessStore;
import com.sinthoras.visualprospecting.Config;
import com.sinthoras.visualprospecting.integration.model.render.DimensionStoneBackground;

import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.IOreMaterial;

/** Draws a guess like a VisualProspecting vein icon, with a question mark in its bottom-right corner. */
public final class GuessRenderStep extends UniversalInteractableStep<GuessLocation> {

    /** A guess is always a little darker than a confirmed vein. */
    private static final int GUESS_DIM_ALPHA = 60;
    /** Darker than VisualProspecting's 150 for veins the search does not match, since a guess starts darker. */
    private static final int SEARCH_MISS_DIM_ALPHA = 190;
    private static final int GUESSED_COLOR = 0xFFFFFF;
    private static final int REQUESTED_COLOR = 0xFFD700;
    private static final int NO_ANSWER_COLOR = 0xFF5555;
    private static final int LABEL_COLOR = 0xBFBFBF;
    private static final int SEARCH_MISS_LABEL_COLOR = 0x7F7F7F;
    /** Icon pixels per question-mark font scale step; larger keeps the mark smaller next to the ore. */
    private static final double ICON_PIXELS_PER_MARK_SCALE = 28;
    private static final double MIN_MARK_SCALE = 0.5;
    /** Padding drawLabel puts around its text, in unscaled font pixels. */
    private static final int LABEL_PADDING = 2;

    private final int fontHeight = Minecraft.getMinecraft().fontRenderer.FONT_HEIGHT;
    private final int markWidth = Minecraft.getMinecraft().fontRenderer.getStringWidth("?");

    public GuessRenderStep(GuessLocation location) {
        super(location);
        setFontScale(1.2f);
        setMinScale(1);
    }

    @Override
    public void preRender(double topX, double topY, float drawScale, double zoom) {
        // Same size as VisualProspecting's markers, so a guess lines up with the vein that replaces it.
        double iconSize = isXaero ? 10 * zoom : 32 * drawScale * getZoomScale(1, 2, 3, 5);
        setSize(iconSize);
        setOffset(-iconSize / 2);
    }

    @Override
    public void draw(double topX, double topY, float drawScale, double zoom) {
        IIcon background = DimensionStoneBackground.getBackgroundIcon(location.getDimensionId());
        DrawUtils.drawQuad(background, topX, topY, width, height, 0xFFFFFF, 255);

        IIconContainer oreIcon = location.getOreIcon();
        if (oreIcon != null) {
            DrawUtils.drawQuad(oreIcon.getIcon(), topX, topY, width, height, location.getColor(), 255);
            IIcon overlay = oreIcon.getOverlayIcon();
            if (overlay != null) DrawUtils.drawQuad(overlay, topX, topY, width, height, 0xFFFFFF, 255);
        }
        boolean isSearchMatch = location.isSearchMatch();
        DrawUtils
            .drawRect(topX, topY, width, height, 0x000000, isSearchMatch ? GUESS_DIM_ALPHA : SEARCH_MISS_DIM_ALPHA);

        // Tuck the mark and its backing box into the bottom-right corner, clear of the ore texture's middle.
        double markScale = Math.max(MIN_MARK_SCALE, width / ICON_PIXELS_PER_MARK_SCALE);
        DrawUtils.drawLabel(
            "?",
            topX + width - (markWidth / 2.0 + LABEL_PADDING) * markScale,
            topY + height - fontHeight * markScale,
            getMarkColor(
                location.getGuess()
                    .getState()),
            0x000000,
            true,
            markScale);

        if (zoom >= Config.minZoomLevelForOreLabel) {
            double labelScale = isXaero ? getFontScale() : getFontScale() * getZoomScale(1.2, 3, 3, 5);
            DrawUtils.drawLabel(
                location.getName() + " ?",
                topX + width / 2,
                topY - (fontHeight + 5) * (isXaero ? 1 : labelScale),
                isSearchMatch ? LABEL_COLOR : SEARCH_MISS_LABEL_COLOR,
                0,
                true,
                labelScale);
        }

        if (location.isActiveAsWaypoint()) {
            DrawUtils.drawHollowRect(topX, topY, width, height, 0xFFD700, 204, width / 8);
        }
    }

    @Override
    public void getTooltip(List<String> list) {
        VeinGuess guess = location.getGuess();
        list.add(EnumChatFormatting.YELLOW + I18n.format("gtnhprospector.guess.title"));
        list.add(EnumChatFormatting.WHITE + location.getName());
        list.add(EnumChatFormatting.GRAY + I18n.format("gtnhprospector.guess.ores", joinOreNames(guess)));
        switch (guess.getState()) {
            case Guessed:
                list.add(
                    EnumChatFormatting.AQUA + I18n
                        .format("gtnhprospector.guess.state.guessed", ProspectorConstants.CONFIRM_DISTANCE_BLOCKS));
                break;
            case Requested:
                list.add(EnumChatFormatting.GOLD + I18n.format("gtnhprospector.guess.state.requested"));
                break;
            case NoAnswer:
                list.add(EnumChatFormatting.RED + I18n.format("gtnhprospector.guess.state.noanswer"));
                break;
        }
        list.add(
            EnumChatFormatting.DARK_GRAY + I18n
                .format("gtnhprospector.guess.dismiss", Keyboard.getKeyName(NavigatorApi.ACTION_KEY.getKeyCode())));
    }

    @Override
    public boolean isMouseOver(int mouseX, int mouseY) {
        return mouseX >= getX() && mouseX <= getX() + width && mouseY >= getY() && mouseY <= getY() + height;
    }

    @Override
    public void onActionKeyPressed() {
        VeinGuessStore.INSTANCE.dismiss(location.getGuess());
    }

    private static int getMarkColor(GuessState state) {
        switch (state) {
            case Requested:
                return REQUESTED_COLOR;
            case NoAnswer:
                return NO_ANSWER_COLOR;
            default:
                return GUESSED_COLOR;
        }
    }

    private static String joinOreNames(VeinGuess guess) {
        List<IOreMaterial> ores = guess.getFoundOres();
        StringBuilder builder = new StringBuilder();
        for (int i = 0, count = ores.size(); i < count; i++) {
            if (i > 0) builder.append(", ");
            builder.append(
                ores.get(i)
                    .getLocalizedName());
        }
        return builder.toString();
    }
}
