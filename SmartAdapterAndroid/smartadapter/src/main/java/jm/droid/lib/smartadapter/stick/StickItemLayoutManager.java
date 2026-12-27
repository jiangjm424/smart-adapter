package jm.droid.lib.smartadapter.stick;

import android.view.View;

import androidx.annotation.NonNull;

/** Identifies the active sticky item so decorations can adapt their drawing. */
public interface StickItemLayoutManager {
    boolean isHover(@NonNull View view);
}
