package net.to0pa.tab_assembler.client.impl.fabric;

//? if fabric {
import dev.kikugie.fletching_table.fabric.Entrypoint;
import net.fabricmc.api.ClientModInitializer;
import net.to0pa.tab_assembler.client.TabAssemblerClient;
import org.jetbrains.annotations.ApiStatus;

@ApiStatus.Internal
@Entrypoint("client")
public final class TabAssemblerFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        TabAssemblerClient.init();
    }
}
//?}
