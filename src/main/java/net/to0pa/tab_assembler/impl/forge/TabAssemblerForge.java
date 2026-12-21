package net.to0pa.tab_assembler.impl.forge;

//? if forge {
/*import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.to0pa.tab_assembler.TabAssembler;
import net.to0pa.tab_assembler.client.TabAssemblerClient;
import org.jetbrains.annotations.ApiStatus;

@ApiStatus.Internal
@Mod(TabAssembler.MOD_ID)
public final class TabAssemblerForge {
    public TabAssemblerForge() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            TabAssemblerClient.init();
        }
    }
}
*///?}
