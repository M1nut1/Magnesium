package dev.magnesium.mixin.etf;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;



import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;



import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.magnesium.etf.ETF;
import dev.magnesium.etf.config.ETFConfig;
import dev.magnesium.etf.config.screens.ETFConfigScreenMain;
import dev.magnesium.etf.utils.ETFUtils2;
import dev.magnesium.etf.utils.UScreen;

import java.nio.file.Path;
import java.util.Objects;

@Mixin(PackSelectionScreen.class)
public abstract class MixinPackScreen extends Screen {


    @Unique
    private static final ResourceLocation etf$FOCUSED = ETFUtils2.res("entity_features", "textures/gui/settings_focused.png");
    @Unique
    private static final ResourceLocation etf$UNFOCUSED = ETFUtils2.res("entity_features", "textures/gui/settings_unfocused.png");
    @Shadow
    @Final
    private Path packDir;
    @Shadow
    private Button doneButton;

    @Unique
    private ImageButton etf$button = null;

    @SuppressWarnings("unused")
    protected MixinPackScreen(Component title) {
        super(title);
    }















    @Inject(method = "init", at = @At("TAIL"))
    private void etf$etfButton(CallbackInfo ci) {

        if (ETF.config().getConfig().configButtonLoc == ETFConfig.SettingsButtonLocation.OFF) return;

        if (this.minecraft == null
                || !this.packDir.equals(this.minecraft.getResourcePackDirectory())
                || (ETF.isFabric() != ETF.FABRIC_API))
            return;

//        int x = doneButton.getX() + doneButton.getWidth() + 8;
//        int y = doneButton.getY();

        int[] vals = etf$etfButtonReSize();
        if (vals == null) return;
        int x = vals[0];
        int y = vals[1];

        etf$button = this.addRenderableWidget(new ImageButton(
                x, y, 24, 20,



                       0, 0, 20, etf$UNFOCUSED,

                (button) -> UScreen.setScreen(new ETFConfigScreenMain(this))



                    ) {
            {
                setTooltip(Tooltip.create(ETF.getTextFromTranslation(
                        "config.entity_features.button_tooltip")));
            }

            //override required because textured button widget just doesnt work
            @Override







            public void renderWidget(GuiGraphics context, int mouseX, int mouseY, float delta) {




                ResourceLocation identifier = this.isHoveredOrFocused() ? etf$FOCUSED : etf$UNFOCUSED;





                    context.blit(



                identifier, this.getX(), this.getY(), 0, 0, this.width, this.height, this.width, this.height);

                }
        });


    }

    @Unique
    private int @Nullable [] etf$etfButtonReSize() {
        int x, y;

        switch (ETF.config().getConfig().configButtonLoc) {
            case BOTTOM_RIGHT -> {
                x = doneButton.getX() + doneButton.getWidth() + 8;
                y = doneButton.getY();
            }
            case BOTTOM_LEFT -> {
                int middle = width / 2;
                int bottomRight = doneButton.getX() + doneButton.getWidth() + 8;
                int offset = bottomRight - middle;
                x = middle - offset - 24;
                y = doneButton.getY();
            }
            case TOP_RIGHT -> {
                x = doneButton.getX() + doneButton.getWidth() + 8;
                y = height - doneButton.getY() - doneButton.getHeight();
            }
            case TOP_LEFT -> {
                var middle = width / 2;
                var bottomRight = doneButton.getX() + doneButton.getWidth() + 8;
                var offset = bottomRight - middle;
                x = middle - offset - 24;
                y = height - doneButton.getY() - doneButton.getHeight();
            }
            default -> {
                return null;
            }
        }
        return new int[]{x, y};
    }
}


