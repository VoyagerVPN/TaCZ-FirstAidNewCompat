package ru.ranazy.tacz_firstaid_new_compat;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(TaCZFirstAidNewCompat.MOD_ID)
public class TaCZFirstAidNewCompat {
    public static final String MOD_ID = "tacz_firstaid_new_compat";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TaCZFirstAidNewCompat() {
        LOGGER.info("Initializing TaCZ First Aid New Compat (NeoForge 1.21.1)");
    }
}
