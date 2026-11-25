package com.otectus.immersivesmithing.client.compat.ponder;

import net.createmod.ponder.api.scene.PonderStoryBoard;

/** One lesson's scene: the bench it is played on and its storyboard. */
record TutorialScene(SceneKit.Layout layout, PonderStoryBoard board) {}
