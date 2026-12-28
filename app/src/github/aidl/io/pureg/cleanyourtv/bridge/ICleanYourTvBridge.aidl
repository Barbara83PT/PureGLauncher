package io.pureg.cleanyourtv.bridge;

import android.os.Bundle;

interface ICleanYourTvBridge {
    Bundle getStatus(String hostLauncherPackage);

    boolean grantReadTvListings(String hostLauncherPackage);

    boolean repairRecoveryHome(String hostLauncherPackage);

    Bundle queryWatchNext(boolean includeAppChannels, String hostLauncherPackage);

    boolean pinDefaultHome(String hostLauncherPackage, String activityComponent);

    boolean restoreStockLauncher(String hostLauncherPackage, boolean reenableDisabledPackages);

    boolean syncAppearance(String hostLauncherPackage, String profileName, String dayNightMode);

    boolean grantRestrictedSettings(String hostLauncherPackage);
}
