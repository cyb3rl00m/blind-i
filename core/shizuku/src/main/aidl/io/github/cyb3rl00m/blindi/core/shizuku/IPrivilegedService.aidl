package io.github.cyb3rl00m.blindi.core.shizuku;

import android.os.Bundle;

// Runs inside Shizuku's process (shell or root identity). Every method is a fixed, validated
// operation; there is deliberately no method that runs an arbitrary command.
// Each method returns a Bundle with "exit" (int) and "output" (String).
interface IPrivilegedService {
    // Reserved transaction code used by Shizuku to stop user services.
    void destroy() = 16777114;

    int uid() = 1;
    Bundle disablePackage(String packageName, int userId) = 2;
    Bundle enablePackage(String packageName, int userId) = 3;
    Bundle uninstallForUser(String packageName, int userId) = 4;
    Bundle restorePackage(String packageName, int userId) = 5;
    Bundle revokePermission(String packageName, String permission, int userId) = 6;
    Bundle setPrivateDns(String mode, String hostname) = 7;
    Bundle setSuspended(String packageName, boolean suspended, int userId) = 8;
    Bundle forceStop(String packageName, int userId) = 9;
}
