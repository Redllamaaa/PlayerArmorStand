package com.danrus.pas.render.gui;

import com.danrus.pas.PlayerArmorStandsClient;
import com.danrus.pas.api.info.NameInfo;
import com.danrus.pas.impl.features.CapeFeature;
import com.danrus.pas.impl.features.DisplayNameFeature;
import com.danrus.pas.render.gui.tabs.Tab;
import com.danrus.pas.render.gui.widgets.TabButton;
import com.danrus.pas.render.gui.tabs.TabManager;
import com.danrus.pas.render.gui.widgets.ButtonWithIcon;
import com.danrus.pas.render.gui.widgets.EnterEditBox;
import com.danrus.pas.render.gui.widgets.PasSliderButtonImpl;
import com.danrus.pas.render.gui.widgets.TextWidget;
import com.danrus.pas.utils.mc.Id;

import com.danrus.pas.impl.data.skin.FileTextureSkinData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Rotations;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class PasConfiguratorScreen extends Screen {

    public static final Identifier BACKGROUND_TEXTURE = Id.pas("pas_gui");

    public static final Identifier MOJANG_LOGO = Id.pas("mojang");
    public static final Identifier NAMEMC_LOGO = Id.pas("namemc");
    public static final Identifier MCCAPES_LOGO = Id.pas("minecraftcapes");
    public static final Identifier FILE_LOGO = Id.pas("file");
    public static final Identifier WIDE_ARM_LOGO = Id.pas("wide");
    public static final Identifier SLIM_ARM_LOGO = Id.pas("slim");

    public static final Identifier YES_LOGO = Id.pas("yes");
    public static final Identifier NO_LOGO = Id.pas("no");

    private static final float ANIMATION_SPEED = 0.5f;

    private float currentRotation = 0f;
    private float targetRotation = 0f;
    private float currentHeadX = 0f;
    private float currentHeadY = 0f;
    private float currentHeadZ = 0f;
    private float targetHeadX = 0f;
    private float targetHeadY = 0f;
    private float targetHeadZ = 0f;
    private boolean isAnimating = false;

    private AnimationState currentAnimationState = AnimationState.IDLE;

    public final TabButton skinTabButton;
    public final TabButton capeTabButton;
    public final TabButton overlayTabButton;

    private final Button acceptButton;
    private final Button cancelButton;
    private final ArmorStand entity;
    private final ArmorStandNamerAdapter parent;

    private final ButtonWithIcon skinProviderButton;
    private final ButtonWithIcon armTypeButton;
    private final ButtonWithIcon armTypeButton2;

    private final TextWidget openFolderLabel;
    private final Button openFolderButton;

    private final ButtonWithIcon capeAciveButton;
    private final ButtonWithIcon capeProviderButton;

    private NameInfo.Builder info;

    private final TabManager tabManager;

    public PasConfiguratorScreen(ArmorStandNamerAdapter parent) {
        super(Component.literal("Player Armor Stand Configurator"));
        this.parent = parent;
        this.entity = new ArmorStand(Minecraft.getInstance().level, 0, 0, 0);
        this.entity.setId(-1);
        this.info = NameInfo.parse(parent.getNameInputValue()).toBuilder();
        setEntityName(this.info.compile());

        this.acceptButton = Button.builder(Component.translatable("pas.menu.accept").withStyle(ChatFormatting.GREEN), b -> acceptName()).bounds(width, height/2 - 110, 100, 20).build();
        this.cancelButton = Button.builder(Component.translatable("pas.menu.cancel").withStyle(ChatFormatting.RED), b -> Minecraft.getInstance().setScreenAndShow(parent.getScreen())).bounds(width, height/2 + 110, 100, 20).build();

        skinTabButton = new TabButton(5, 5, 80, 15, Component.translatable("pas.menu.tab.skin"));
        capeTabButton = new TabButton(105, 5, 80, 15, Component.translatable("pas.menu.tab.cape"));
        overlayTabButton = new TabButton(205, 5, 80, 15, Component.translatable("pas.menu.tab.overlay"));

        skinProviderButton = new ButtonWithIcon(0, 0, 120, 20,
                MOJANG_LOGO, Component.translatable("pas.menu.tab.skin.provider." + info.getDesiredProvider().toLowerCase()),
                button -> changeSkinProvider(info.getDesiredProvider(), button)
                );

        armTypeButton = new ButtonWithIcon(0, 0, 120, 20,
                info.isSlim() ? SLIM_ARM_LOGO : WIDE_ARM_LOGO,
                Component.translatable("pas.menu.tab.skin.arm_type." + (info.isSlim() ? "slim" : "wide")),
                button -> {
                    info.setSlim(!info.isSlim());
                    ((ButtonWithIcon) button).icon = info.isSlim() ? SLIM_ARM_LOGO : WIDE_ARM_LOGO;
                    button.setMessage(Component.translatable("pas.menu.tab.skin.arm_type." + (info.isSlim() ? "slim" : "wide")));
                    setEntityName(info.compile());
                });

        armTypeButton2 = new ButtonWithIcon(0, 0, 120, 20,
                info.isSlim() ? SLIM_ARM_LOGO : WIDE_ARM_LOGO,
                Component.translatable("pas.menu.tab.skin.arm_type." + (info.isSlim() ? "slim" : "wide")),
                button -> {
                    info.setSlim(!info.isSlim());
                    ((ButtonWithIcon) button).icon = info.isSlim() ? SLIM_ARM_LOGO : WIDE_ARM_LOGO;
                    button.setMessage(Component.translatable("pas.menu.tab.skin.arm_type." + (info.isSlim() ? "slim" : "wide")));
                    setEntityName(info.compile());
                });

        capeProviderButton = new ButtonWithIcon(0, 0, 120, 20,
                MOJANG_LOGO,
                Component.translatable("pas.menu.tab.cape.provider." + info.getFeature(CapeFeature.class).getProvider().toLowerCase()),
                button -> {
                    switch (info.getFeature(CapeFeature.class).getProvider()) {
                        case "M" -> {
                            info.setCapeProvider("A");
                            button.setMessage(Component.translatable("pas.menu.tab.cape.provider.a"));
                        }
                        case "A" -> {
                            info.setCapeProvider("I");
                            button.setMessage(Component.translatable("pas.menu.tab.cape.provider.i"));
                        }
                        case "I" ->{
                            info.setCapeProvider("M");
                            button.setMessage(Component.translatable("pas.menu.tab.cape.provider.m"));
                        }
                    }
                    setEntityName(info.compile());
                });

        capeAciveButton = new ButtonWithIcon(0, 0, 120, 20,
                info.hasCape() ? YES_LOGO : NO_LOGO,
                info.hasCape() ? Component.translatable("pas.menu.tab.cape.yes") : Component.translatable("pas.menu.tab.cape.no"),
                button -> {
                    info.setCapeEnabled(!info.hasCape());
                    ((ButtonWithIcon) button).icon = info.hasCape() ? YES_LOGO : NO_LOGO;
                    button.setMessage(Component.translatable("pas.menu.tab.cape." + (info.hasCape() ? "yes" : "no")));
                    setEntityName(info.compile());
                });

        openFolderLabel = new TextWidget(0, 0, 100, 20, Component.translatable("pas.menu.tab.skin.open_folder"));
        openFolderButton = Button.builder(Component.translatable("pas.menu.tab.skin.open_folder.button"), button -> {
            FileTextureSkinData.SKINS_PATH.toFile().mkdirs();
            try {
                if (java.awt.Desktop.isDesktopSupported()) {
                    java.awt.Desktop.getDesktop().open(FileTextureSkinData.SKINS_PATH.toFile());
                }
            } catch (java.io.IOException exception) {
                PlayerArmorStandsClient.LOGGER.error("Failed to open skins directory", exception);
            }
        }).bounds(0, 0, 120, 20).build();

        this.tabManager = new TabManager(this);

        setupTabs();
    }

    private void setupTabs() {
        // --- Skin Tab ---
        EnterEditBox nameBox = new EnterEditBox(Minecraft.getInstance().font, 0, 0, 100, 20, Component.literal("Name"), editBox -> {
            info.setBase(editBox.getValue());
            setEntityName(info.compile());
        });
        nameBox.setValue(info.base());
        TextWidget nameLabel = new TextWidget(0, 0, 100, 20, Component.translatable("pas.menu.tab.skin.name")).setTooltip(Component.translatable("pas.menu.tab.skin.name.tooltip"));
        ImageButton acceptNameButton = new ImageButton(0, 0, 20, 20,
                new WidgetSprites(
                        Id.pas("accept"),
                        Id.pas("accept_disabled"),
                        Id.pas("accept_highlighted")
                ),
                button -> {
                    info.setBase(nameBox.getValue());
                    setEntityName(info.compile());
                }
        );
        TextWidget skinProviderLabel = new TextWidget(0, 0, 100, 20, Component.translatable("pas.menu.tab.skin.provider"));
        TextWidget armTypeLabel = new TextWidget(0, 0, 100, 20, Component.translatable("pas.menu.tab.skin.arm_type"));

        Tab skinTab = new Tab("skin", (width, height) -> {
            nameLabel.setPosition(Math.round(width / 2f + 2), Math.round(height / 2f - 87));
            nameBox.setPosition(Math.round(width / 2f - 8), Math.round(height / 2f - 70));
            acceptNameButton.setPosition(Math.round(width / 2f + 92), Math.round(height / 2f - 70));
            skinProviderLabel.setPosition(Math.round(width / 2f + 2), Math.round(height / 2f - 50));
            skinProviderButton.setPosition(Math.round(width / 2f - 8), Math.round(height / 2f - 30));
            armTypeLabel.setPosition(Math.round(width / 2f + 2), Math.round(height / 2f - 10));
            armTypeButton.setPosition(Math.round(width / 2f - 8), Math.round(height / 2f + 10));
            openFolderLabel.setPosition(Math.round(width / 2f + 2), Math.round(height / 2f + 30));
            openFolderButton.setPosition(Math.round(width / 2f - 8), Math.round(height / 2f + 50));
        });

        skinTab.addWidget(nameBox);
        skinTab.addWidget(nameLabel);
        skinTab.addWidget(acceptNameButton);
        skinTab.addWidget(skinProviderLabel);
        skinTab.addWidget(skinProviderButton);
        skinTab.addWidget(armTypeLabel);
        skinTab.addWidget(armTypeButton);
        skinTab.addWidget(openFolderLabel);
        skinTab.addWidget(openFolderButton);

        // -- Cape Tab ---

        TextWidget capeActiveLabel = new TextWidget(0, 0, 100, 20, Component.translatable("pas.menu.tab.cape.label"));

        TextWidget capeProviderLabel = new TextWidget(0, 0, 100, 20, Component.translatable("pas.menu.tab.cape.provider"));

        TextWidget capeNameLabel = new TextWidget(0, 0, 100, 20, Component.translatable("pas.menu.tab.cape.name")).setTooltip(Component.translatable("pas.menu.tab.cape.name.tooltip"));

        TextWidget armTypeLabel2 = new TextWidget(0, 0, 100, 20, Component.translatable("pas.menu.tab.skin.arm_type"));

        EnterEditBox capeNameBox = new EnterEditBox(Minecraft.getInstance().font, 0, 0, 100, 20, Component.literal("Cape Name"), editBox -> {
            info.setCapeId(editBox.getValue());
            setEntityName(info.compile());
        });

        capeNameBox.setValue(info.getFeature(CapeFeature.class).getId());

        ImageButton acceptCapeButton = new ImageButton(0, 0, 20, 20,
                new WidgetSprites(
                        Id.pas("accept"),
                        Id.pas("accept_disabled"),
                        Id.pas("accept_highlighted")
                ),
                button -> {
                    info.setCapeId(capeNameBox.getValue());
                    setEntityName(info.compile());
                }
        );

        Tab capeTab = new Tab("cape", (width, height) -> {
            capeActiveLabel.setPosition(Math.round(width / 2f + 2), Math.round(height / 2f - 87));
            capeAciveButton.setPosition(Math.round(width / 2f - 8), Math.round(height / 2f - 70));
            armTypeLabel2.setPosition(Math.round(width / 2f + 2), Math.round(height / 2f - 50));
            armTypeButton2.setPosition(Math.round(width / 2f - 8), Math.round(height / 2f - 30));
            capeProviderLabel.setPosition(Math.round(width / 2f + 2), Math.round(height / 2f - 10));
            capeProviderButton.setPosition(Math.round(width / 2f - 8), Math.round(height / 2f + 10));
            capeNameLabel.setPosition(Math.round(width / 2f + 2), Math.round(height / 2f + 30));
            capeNameBox.setPosition(Math.round(width / 2f - 8), Math.round(height / 2f + 50));
            armTypeLabel2.setPosition(Math.round(width / 2f + 2), Math.round(height / 2f - 50));
            armTypeButton2.setPosition(Math.round(width / 2f - 8), Math.round(height / 2f - 30));
            acceptCapeButton.setPosition(Math.round(width / 2f + 92), Math.round(height / 2f + 50));
        });

        capeTab.addWidget(capeActiveLabel);
        capeTab.addWidget(capeAciveButton);
        capeTab.addWidget(armTypeLabel2);
        capeTab.addWidget(armTypeButton2);
        capeTab.addWidget(capeProviderLabel);
        capeTab.addWidget(capeProviderButton);
        capeTab.addWidget(capeNameLabel);
        capeTab.addWidget(capeNameBox);
        capeTab.addWidget(acceptCapeButton);

        // --- Misc Tab ---

        TextWidget blockTextureNameLabel = new TextWidget(0, 0, 100, 20, Component.translatable("pas.menu.tab.overlay.name")).setTooltip(Component.translatable("pas.menu.tab.overlay.name.tooltip"));
        EnterEditBox blockTextureNameBox = new EnterEditBox(Minecraft.getInstance().font, 0, 0, 100, 20, Component.literal("Overlay Name"), editBox -> {
            info.setOverlay(editBox.getValue());
            info.setBlend(Math.max(0, Math.min(100, info.overlayBlend()))); // Ensure blend is between 0 and 100
            setEntityName(info.compile());
        });
        PasSliderButtonImpl overlayBlendSlider = new PasSliderButtonImpl(0, 0, 120, 20, Component.literal(info.overlayBlend() + "%"), info.overlayBlend(), (i) -> info.setBlend(i));
        ImageButton acceptOverlayNameButton = new ImageButton(0, 0, 20, 20,
                new WidgetSprites(
                        Id.pas("accept"),
                        Id.pas("accept_disabled"),
                        Id.pas("accept_highlighted")
                ),
                button -> {
                    info.setOverlay(blockTextureNameBox.getValue());
                    info.setBlend(Math.max(0, Math.min(100, info.overlayBlend()))); // Ensure blend is between 0 and 100
                    setEntityName(info.compile());
                }
        );
        TextWidget displayNameLabel = new TextWidget(0, 0, 100, 20, Component.translatable("pas.menu.tab.overlay.display_name")).setTooltip(Component.translatable("pas.menu.tab.overlay.display_name.tooltip"));
        EnterEditBox displayNameBox = new EnterEditBox(Minecraft.getInstance().font, 0, 0, 100, 20, Component.literal("Display Name"), editBox -> {
            info.setDisplayName(editBox.getValue());
            setEntityName(info.compile());
        });
        ImageButton acceptDisplayNameButton = new ImageButton(0, 0, 20, 20,
                new WidgetSprites(
                        Id.pas("accept"),
                        Id.pas("accept_disabled"),
                        Id.pas("accept_highlighted")
                ),
                button -> {
                    info.setDisplayName(displayNameBox.getValue());
                    setEntityName(info.compile());
                }
        );
        blockTextureNameBox.setValue(info.overlayTexture());
        DisplayNameFeature displayNameFeature = info.getFeature(DisplayNameFeature.class);
        if (displayNameFeature != null && displayNameFeature.isEnabled()) {
            displayNameBox.setValue(displayNameFeature.getName());
        }
        TextWidget blockTextureBlendLabel = new TextWidget(0, 0, 100, 20, Component.translatable("pas.menu.tab.overlay.blend"));
        TextWidget playerSkinLabel = new TextWidget(0, 0, 100, 20, Component.translatable("pas.menu.tab.overlay.player_skin")).setTooltip(Component.translatable("pas.menu.tab.overlay.player_skin.tooltip"));
        ButtonWithIcon playerSkinButton = new ButtonWithIcon(0, 0, 120, 20,
                info.isDisabled() ? NO_LOGO : YES_LOGO,
                Component.translatable("pas.menu.tab.cape." + (info.isDisabled() ? "no" : "yes")),
                button -> {
                    info.setDisabled(!info.isDisabled());
                    ((ButtonWithIcon) button).icon = info.isDisabled() ? NO_LOGO : YES_LOGO;
                    button.setMessage(Component.translatable("pas.menu.tab.cape." + (info.isDisabled() ? "no" : "yes")));
                    setEntityName(info.compile());
                });

        Tab overlayTab = new Tab("overlay", (width, height) -> {
            blockTextureNameLabel.setPosition(Math.round(width / 2f + 2), Math.round(height / 2f - 87));
            blockTextureNameBox.setPosition(Math.round(width / 2f - 8), Math.round(height / 2f - 70));
            acceptOverlayNameButton.setPosition(Math.round(width / 2f + 92), Math.round(height / 2f - 70));
            blockTextureBlendLabel.setPosition(Math.round(width / 2f + 2), Math.round(height / 2f - 50));
            overlayBlendSlider.setPosition(Math.round(width / 2f - 8), Math.round(height / 2f - 30));
            displayNameLabel.setPosition(Math.round(width / 2f + 2), Math.round(height / 2f - 10));
            displayNameBox.setPosition(Math.round(width / 2f - 8), Math.round(height / 2f + 10));
            acceptDisplayNameButton.setPosition(Math.round(width / 2f + 92), Math.round(height / 2f + 10));
            playerSkinLabel.setPosition(Math.round(width / 2f + 2), Math.round(height / 2f + 30));
            playerSkinButton.setPosition(Math.round(width / 2f - 8), Math.round(height / 2f + 50));
        });

        overlayTab.addWidget(blockTextureNameLabel);
        overlayTab.addWidget(blockTextureNameBox);
        overlayTab.addWidget(acceptOverlayNameButton);
        overlayTab.addWidget(blockTextureBlendLabel);
        overlayTab.addWidget(overlayBlendSlider);
        overlayTab.addWidget(displayNameLabel);
        overlayTab.addWidget(displayNameBox);
        overlayTab.addWidget(acceptDisplayNameButton);
        overlayTab.addWidget(playerSkinLabel);
        overlayTab.addWidget(playerSkinButton);


        tabManager.addTab(skinTabButton, skinTab);
        tabManager.addTab(capeTabButton, capeTab);
        tabManager.addTab(overlayTabButton, overlayTab);
    }

    @Override
    protected void init() {
//        this.addRenderableWidget(rotateButton); // Removed =(
        tabManager.init(this::addRenderableWidget);
        this.addRenderableWidget(acceptButton);
        this.addRenderableWidget(cancelButton);
        repositionElements(this.width, this.height);
    }

    private void repositionElements(int width, int height) {
        this.addRenderableWidget(skinTabButton);
        this.addRenderableWidget(capeTabButton);
        this.addRenderableWidget(overlayTabButton);

        this.acceptButton.setPosition(width/2 + 10, height/2 + 120);
        this.cancelButton.setPosition(width/2 - 110, height/2 + 120);

        this.skinTabButton.setPosition(width/2 - 124, height/2 - 109);
        this.capeTabButton.setPosition(width/2 - 43, height/2 - 109);
        this.overlayTabButton.setPosition(width/2 + 38, height/2 - 109);
        tabManager.reposition(width, height);
    }

    @Override
    public void resize(int width, int height) {
        super.resize(width, height);
        repositionElements(width, height);
    }


    @Override
    public boolean isPauseScreen() {
        return false;
    }


    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        int mouseX = g.mouseX(), mouseY = g.mouseY(); float partialTick = g.partialTicks();
        super.extractBackground(g);
        g.blitSprite(net.minecraft.client.gui.GuiPipeline.TEXTURED, BACKGROUND_TEXTURE, this.width / 2 - 128, this.height / 2 - 128 + 18, 256, 256);
    }

    @Override
    public void tick() {
        super.tick();
        if (tabManager.getActiveTab().getName().equals("cape")) {
            this.currentAnimationState = AnimationState.CAPE;
        } else {
            this.currentAnimationState = AnimationState.IDLE;
        }

        boolean showOpenFolder = "F".equals(info.getDesiredProvider()) && tabManager.getActiveTab().getName().equals("skin");
        openFolderButton.setVisible(showOpenFolder);
        openFolderLabel.setVisible(showOpenFolder);
        openFolderButton.active = showOpenFolder;
        openFolderLabel.active = showOpenFolder;

        animateRotation(currentAnimationState);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        int mouseX = g.mouseX(), mouseY = g.mouseY(); float partialTick = g.partialTicks();

        super.extractRenderState(g);

        if (isAnimating) {
            currentRotation = lerp(currentRotation, targetRotation, ANIMATION_SPEED, partialTick);
            currentHeadX = lerp(currentHeadX, targetHeadX, ANIMATION_SPEED, partialTick);
            currentHeadY = lerp(currentHeadY, targetHeadY, ANIMATION_SPEED, partialTick);
            currentHeadZ = lerp(currentHeadZ, targetHeadZ, ANIMATION_SPEED, partialTick);

            if (Math.abs(currentRotation - targetRotation) < 0.01f) {
                isAnimating = false;
            }
        }

        if (info.getDesiredProvider().equals("M")) {
            skinProviderButton.icon = MOJANG_LOGO;
        } else if (info.getDesiredProvider().equals("N")) {
            skinProviderButton.icon = NAMEMC_LOGO;
        } else if (info.getDesiredProvider().equals("F")) {
            skinProviderButton.icon = FILE_LOGO;
        }

        if (info.getFeature(CapeFeature.class).getProvider().equals("M")) {
            capeProviderButton.icon = MOJANG_LOGO;
        } else if (info.getFeature(CapeFeature.class).getProvider().equals("A")) {
            capeProviderButton.icon = NAMEMC_LOGO;
        } else if (info.getFeature(CapeFeature.class).getProvider().equals("I")) {
            capeProviderButton.icon = MCCAPES_LOGO;
        }
        g.centeredText(Minecraft.getInstance().font, Component.translatable("pas.menu.name"), this.width / 2, 15, 0xFFFFFF);
        entity.setHeadPose(new Rotations(currentHeadX, currentHeadY, currentHeadZ));

        Quaternionf rotation = new Quaternionf().rotateX((float) Math.PI * 1.1F)
                .rotateY((float) Math.toRadians(currentRotation + 30F));

        int left = this.width / 2 - 130; // Approx. left boundary
        int top = this.height / 2 - 70;  // Approx. top boundary
        int right = this.width / 2 - 18; // Approx. right boundary
        int bottom = this.height / 2 + 120; // Approx. bottom boundary
        float scale = 70.0F; // Adjust scale as needed
        Vector3f translation = new Vector3f(0.1f, 0.75f, 0); // Use default translation

        renderEntityInInventory12111(
                g,
                left,
                top,
                right,
                bottom,
                scale,
                translation,
                rotation,
                null,
                entity
        );
    }

    private float lerp(float start, float end, float speed, float partialTick) {
        return start + (end - start) * speed * partialTick;
    }

    @Override
    public void onClose() {
        this.minecraft.setScreenAndShow(parent.getScreen());
        acceptName();
    }

    private void setEntityName(String name) {
        if (name != null && !name.isEmpty()) {
            entity.setCustomName(Component.literal(name));
        } else {
            entity.setCustomName(null);
        }
    }

    private void animateRotation(AnimationState state) {
        isAnimating = true;
        switch (state) {
            case IDLE -> {
                targetRotation = 0f;
                targetHeadX = 0f;
                targetHeadY = 0f;
                targetHeadZ = 0f;
            }
            case CAPE -> {
                targetRotation = 180f;
                targetHeadX = 10f;
                targetHeadY = -120f;
                targetHeadZ = 0f;
            }
        }
    }

    private void acceptName() {
        Minecraft.getInstance().setScreenAndShow(parent.getScreen());
        String toAnvil = info.compile();
        parent.setNameInputValue(toAnvil);
    }

    private void changeSkinProvider(String literal, Button button) {
        switch (literal) {
            case "M" -> {
                info.setSkinProvider("N");
                button.setMessage(Component.translatable("pas.menu.tab.skin.provider.n"));
            }
            case "N" -> {
                info.setSkinProvider("F");
                button.setMessage(Component.translatable("pas.menu.tab.skin.provider.f"));
            }
            case "F" -> {
                info.setSkinProvider("M");
                button.setMessage(Component.translatable("pas.menu.tab.skin.provider.m"));
            }
        }
    }

    private enum AnimationState {
        IDLE,
        CAPE,
    }

    public static void renderEntityInInventory12111(GuiGraphicsExtractor guiGraphics, int x1, int y1, int x2, int y2, float scale, Vector3f translation, Quaternionf rotation, @Nullable Quaternionf overrideCameraAngle, LivingEntity entity) {
        EntityRenderDispatcher entityRenderDispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        EntityRenderer<? super LivingEntity, ?> entityRenderer = entityRenderDispatcher.getRenderer(entity);
        net.minecraft.client.renderer.entity.state.EntityRenderState entityRenderState = entityRenderer.createRenderState(entity, 1.0F);
        entityRenderState.lightCoords = 15728880;
        entityRenderState.shadowPieces.clear();
        entityRenderState.outlineColor = 0;
        guiGraphics.entity(entityRenderState, scale, translation, rotation, overrideCameraAngle, x1, y1, x2, y2);
    }
}
