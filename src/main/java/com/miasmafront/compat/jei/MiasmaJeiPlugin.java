package com.miasmafront.compat.jei;

import com.miasmafront.MiasmaFront;
import com.miasmafront.config.MiasmaConfig;
import com.miasmafront.item.GasMaskItem;
import com.miasmafront.registry.ModItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI 专属指南插件：
 * 1. 【大气净化耗材】分类页：展示四阶耗材 PFU 值与适用净化器等级
 * 2. 【T3 流体催化增幅】分类页：展示三档流体的 mB/s 消耗与增幅词条
 * 3. 核心机器/防毒面具/芯片中文操作要领说明页（Ingredient Info）
 */
@JeiPlugin
public class MiasmaJeiPlugin implements IModPlugin {

    public static final ResourceLocation PLUGIN_UID =
            ResourceLocation.fromNamespaceAndPath(MiasmaFront.MODID, "jei_plugin");

    public static final RecipeType<FuelDisplayRecipe> FUEL_TYPE =
            RecipeType.create(MiasmaFront.MODID, "purifier_fuel", FuelDisplayRecipe.class);

    public static final RecipeType<FluidBoostRecipe> FLUID_BOOST_TYPE =
            RecipeType.create(MiasmaFront.MODID, "t3_fluid_boost", FluidBoostRecipe.class);

    public record FuelDisplayRecipe(ItemStack fuel, int pfu, List<ItemStack> compatiblePurifiers, String note) {}
    public record FluidBoostRecipe(List<FluidStack> fluids, String tierTitle, int mbPerSec, String bonusLine) {}

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper guiHelper = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new PurifierFuelCategory(guiHelper),
                new FluidBoostCategory(guiHelper)
        );
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        ItemStack t1 = new ItemStack(ModItems.PURIFIER_T1.get());
        ItemStack t2 = new ItemStack(ModItems.PURIFIER_T2.get());
        ItemStack t3 = new ItemStack(ModItems.PURIFIER_T3.get());

        // 1. 大气净化耗材列表（彻底移除工程代号，直接展示对应净化机图标）
        registration.addRecipes(FUEL_TYPE, List.of(
                new FuelDisplayRecipe(new ItemStack(Items.COAL), MiasmaConfig.PFU_COAL.get(), List.of(t1), "安山大气净化机"),
                new FuelDisplayRecipe(new ItemStack(Items.CHARCOAL), MiasmaConfig.PFU_COAL.get(), List.of(t1), "安山大气净化机"),
                new FuelDisplayRecipe(new ItemStack(ModItems.AIR_FILTER.get()), MiasmaConfig.PFU_AIR_FILTER.get(), List.of(t1, t2), "安山 / 铜制净化机"),
                new FuelDisplayRecipe(new ItemStack(ModItems.TREATED_FILTER.get()), MiasmaConfig.PFU_TREATED_FILTER.get(), List.of(t1, t2, t3), "全系列净化机"),
                new FuelDisplayRecipe(new ItemStack(ModItems.CATALYTIC_CANISTER.get()), MiasmaConfig.PFU_CATALYTIC_CANISTER.get(), List.of(t2, t3), "铜制 / 黄铜净化机")
        ));

        // 2. T3 流体催化增幅列表（动态查找已安装的柴油/乙醇流体，若无则仅展示水）
        List<FluidStack> bioFluids = findFluidsByKeywords("bioethanol", "ethanol", "plant_oil");
        List<FluidStack> petroFluids = findFluidsByKeywords("diesel", "biodiesel", "gasoline");

        List<FluidBoostRecipe> boostRecipes = new ArrayList<>();
        boostRecipes.add(new FluidBoostRecipe(
                List.of(new FluidStack(Fluids.WATER, 1000)),
                "一档 · 工业水冷",
                MiasmaConfig.FLUID_WATER_MB_PER_SEC.get(),
                "半径 +" + MiasmaConfig.FLUID_WATER_RADIUS_BONUS.get() + " 格  |  燃料消耗 ×" + MiasmaConfig.FLUID_WATER_FUEL_MULT.get()
        ));
        boostRecipes.add(new FluidBoostRecipe(
                List.of(new FluidStack(Fluids.LAVA, 1000)),
                "热解 · 岩浆高温热解",
                MiasmaConfig.FLUID_LAVA_MB_PER_SEC.get(),
                "净化强度 +" + MiasmaConfig.FLUID_LAVA_STRENGTH_BONUS.get() + "  |  半径 +" + MiasmaConfig.FLUID_LAVA_RADIUS_BONUS.get() + " 格"
        ));
        if (!bioFluids.isEmpty()) {
            boostRecipes.add(new FluidBoostRecipe(
                    bioFluids,
                    "二档 · 生物醇助燃",
                    MiasmaConfig.FLUID_BIO_MB_PER_SEC.get(),
                    "净化强度 +" + MiasmaConfig.FLUID_BIO_STRENGTH_BONUS.get() + "  |  半径 +" + MiasmaConfig.FLUID_BIO_RADIUS_BONUS.get() + " 格"
            ));
        }
        if (!petroFluids.isEmpty()) {
            boostRecipes.add(new FluidBoostRecipe(
                    petroFluids,
                    "三档 · 石化高能催化",
                    MiasmaConfig.FLUID_PETRO_MB_PER_SEC.get(),
                    "强度 +" + MiasmaConfig.FLUID_PETRO_STRENGTH_BONUS.get() + " | 半径 +" + MiasmaConfig.FLUID_PETRO_RADIUS_BONUS.get() + " | 燃料 ×" + MiasmaConfig.FLUID_PETRO_FUEL_MULT.get()
            ));
        }
        registration.addRecipes(FLUID_BOOST_TYPE, boostRecipes);

        // 3. 中文操作要领信息页（Ingredient Info）
        registration.addIngredientInfo(
                List.of(t1, t2, t3),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.miasmafront.info.purifier")
        );
        registration.addIngredientInfo(
                List.of(
                        new ItemStack(ModItems.GAS_MASK_T1.get()),
                        new ItemStack(ModItems.GAS_MASK_T2.get()),
                        new ItemStack(ModItems.GAS_MASK_T3.get())
                ),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.miasmafront.info.gas_mask")
        );
        registration.addIngredientInfo(
                List.of(
                        new ItemStack(ModItems.CHIP_ENERGY_1.get()), new ItemStack(ModItems.CHIP_ENERGY_2.get()), new ItemStack(ModItems.CHIP_ENERGY_3.get()), new ItemStack(ModItems.CHIP_ENERGY_4.get()),
                        new ItemStack(ModItems.CHIP_RANGE_1.get()), new ItemStack(ModItems.CHIP_RANGE_2.get()), new ItemStack(ModItems.CHIP_RANGE_3.get()), new ItemStack(ModItems.CHIP_RANGE_4.get()),
                        new ItemStack(ModItems.CHIP_STRENGTH_1.get()), new ItemStack(ModItems.CHIP_STRENGTH_2.get()), new ItemStack(ModItems.CHIP_STRENGTH_3.get()), new ItemStack(ModItems.CHIP_STRENGTH_4.get())
                ),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.miasmafront.info.chips")
        );
    }

    private static List<FluidStack> findFluidsByKeywords(String... keywords) {
        List<FluidStack> result = new ArrayList<>();
        for (Fluid f : BuiltInRegistries.FLUID) {
            if (f == Fluids.EMPTY || !f.isSource(f.defaultFluidState())) continue;
            ResourceLocation key = BuiltInRegistries.FLUID.getKey(f);
            String path = key.getPath();
            for (String kw : keywords) {
                if (path.contains(kw)) {
                    result.add(new FluidStack(f, 1000));
                    break;
                }
            }
        }
        return result;
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(ModItems.PURIFIER_T1.get()), FUEL_TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.PURIFIER_T2.get()), FUEL_TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.PURIFIER_T3.get()), FUEL_TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.PURIFIER_T3.get()), FLUID_BOOST_TYPE);
    }

    private static class PurifierFuelCategory implements IRecipeCategory<FuelDisplayRecipe> {
        private final IDrawable icon;

        PurifierFuelCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemStack(new ItemStack(ModItems.TREATED_FILTER.get()));
        }

        @Override public RecipeType<FuelDisplayRecipe> getRecipeType() { return FUEL_TYPE; }
        @Override public Component getTitle() { return Component.translatable("jei.miasmafront.category.fuel"); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 160; }
        @Override public int getHeight() { return 46; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, FuelDisplayRecipe recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 8, 14).addItemStack(recipe.fuel());
            int x = 102;
            for (ItemStack p : recipe.compatiblePurifiers()) {
                builder.addSlot(RecipeIngredientRole.CATALYST, x, 14).addItemStack(p);
                x += 18;
            }
        }

        @Override
        public void draw(FuelDisplayRecipe recipe, IRecipeSlotsView view, GuiGraphics g, double mouseX, double mouseY) {
            g.fill(0, 0, getWidth(), getHeight(), 0x22000000);
            var font = Minecraft.getInstance().font;
            g.drawString(font, "净化容量: " + GasMaskItem.formatNum(recipe.pfu()), 30, 10, 0xFFE8C468, false);
            g.drawString(font, recipe.note(), 30, 26, 0xFFB8C2CC, false);
        }
    }

    private static class FluidBoostCategory implements IRecipeCategory<FluidBoostRecipe> {
        private final IDrawable icon;

        FluidBoostCategory(IGuiHelper guiHelper) {
            this.icon = guiHelper.createDrawableItemStack(new ItemStack(ModItems.PURIFIER_T3.get()));
        }

        @Override public RecipeType<FluidBoostRecipe> getRecipeType() { return FLUID_BOOST_TYPE; }
        @Override public Component getTitle() { return Component.translatable("jei.miasmafront.category.fluid_boost"); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 166; }
        @Override public int getHeight() { return 50; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, FluidBoostRecipe recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 8, 16)
                    .addIngredients(NeoForgeTypes.FLUID_STACK, recipe.fluids())
                    .setFluidRenderer(1000, false, 16, 16);
        }

        @Override
        public void draw(FluidBoostRecipe recipe, IRecipeSlotsView view, GuiGraphics g, double mouseX, double mouseY) {
            g.fill(0, 0, getWidth(), getHeight(), 0x22000000);
            var font = Minecraft.getInstance().font;
            g.drawString(font, recipe.tierTitle() + " (" + recipe.mbPerSec() + " mB/s)", 30, 8, 0xFF78D6C6, false);
            var pose = g.pose();
            pose.pushPose();
            pose.translate(30, 26, 0);
            pose.scale(0.85f, 0.85f, 1.0f);
            g.drawString(font, recipe.bonusLine(), 0, 0, 0xFFE8D59B, false);
            pose.popPose();
        }
    }
}
