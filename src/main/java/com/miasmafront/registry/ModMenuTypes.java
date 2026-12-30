package com.miasmafront.registry;

import com.miasmafront.MiasmaFront;
import com.miasmafront.menu.PurifierMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 容器菜单注册表
 */
public class ModMenuTypes {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, MiasmaFront.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<PurifierMenu>> PURIFIER_MENU =
            MENUS.register("purifier_menu", () -> IMenuTypeExtension.create(PurifierMenu::new));
}
