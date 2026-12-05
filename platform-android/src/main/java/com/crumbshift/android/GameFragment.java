package com.crumbshift.android;

import com.crumbshift.Main;
import com.jme3.app.AndroidHarnessFragment;
import com.jme3.app.LegacyApplication;

public final class GameFragment extends AndroidHarnessFragment {
    @Override
    protected LegacyApplication createApplication() {
        Main game = new Main();
        game.setShowSettings(false);
        return game;
    }
}
