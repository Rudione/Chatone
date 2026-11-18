package io.rudione.chatone.util.system

import android.os.Build

actual val isVertexMeshSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
