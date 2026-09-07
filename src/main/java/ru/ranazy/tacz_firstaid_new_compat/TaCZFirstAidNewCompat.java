package ru.ranazy.tacz_firstaid_new_compat;

import net.minecraftforge.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Main mod class for [TaCZ] First Aid New Compat.
 * This mod provides precise 3D hitbox-based damage distribution when using TacZ with First Aid.
 */
@Mod("tacz_firstaid_new_compat")
public class TaCZFirstAidNewCompat {

    public static final String MOD_ID = "tacz_firstaid_new_compat";
    public static final Logger LOGGER = LogManager.getLogger();

    public TaCZFirstAidNewCompat() {
        LOGGER.info("[TaCZ] First Aid New Compat initialized - providing precise bodypart damage distribution");
    }
}
