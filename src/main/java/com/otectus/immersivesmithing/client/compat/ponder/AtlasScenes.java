package com.otectus.immersivesmithing.client.compat.ponder;

import com.otectus.immersivesmithing.guide.Lessons;
import com.otectus.immersivesmithing.work.ProcessProfile;
import com.otectus.immersivesmithing.work.ProcessState;
import com.otectus.immersivesmithing.work.presentation.SmithClip;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Process Atlas: one lesson per bundled process profile, built by one storyboard from that profile's own data. The
 * piece is the profile's example (its vanilla item where the mod ships one, else the profile's own shape); its parts are
 * named as they come up, in the order the rules allow, on the face they are on, after the parts they need; the smith
 * shapes it by the rules at scene time ({@link ShapingRun}), quenches it for the profile's time, and fits exactly the
 * components the profile declares. Nothing is invented: a profile without flips, fittings or prerequisites shows none.
 */
final class AtlasScenes {
    /** Ticks between blows: the light blow's clip and a breath. */
    private static final int INTERVAL = 13;

    static TutorialScene scene(Lessons lesson) {
        String title = "Process Atlas: " + name(lesson.profile);
        return new TutorialScene(SceneKit.Layout.ANVIL_TROUGH, SceneKit.board(lesson, SceneKit.Layout.ANVIL_TROUGH, title, k -> program(k, lesson)));
    }

    private static void program(SceneKit k, Lessons lesson) {
        k.showStations();
        TutorialExamples.Example example = TutorialExamples.atlas(lesson.profile);
        if (example == null) {
            k.note(100, "This process could not be read from the mod's data, so it cannot be shown here");
            return;
        }
        ProcessProfile profile = example.profile();
        k.example();
        k.note(90, "%1$s is used for: %2$s", name(lesson.profile), patterns(profile));
        if (!example.shippedRecipe()) k.note(90, "No vanilla item is made this way: the piece shows the process's own shape");
        SceneKit.Actor smith = k.actor(k.stand(k.anvil), SceneKit.hammer(), SceneKit.tongs());
        smith.ready(SmithClip.READY_ANVIL);
        WorkpieceData placed = example.forged(7000);
        k.say(90, CatalogScenes.anvilFace(k), "%1$s parts, struck in the order the rules allow", String.valueOf(profile.operations().size()));

        // Shaping: the run works the real piece; the parts are named as the plan reaches them.
        k.onAnvil(placed);
        int length = k.work(smith, placed, INTERVAL, false);
        List<TutorialExamples.Beat> beats = TutorialExamples.plan(placed, INTERVAL, 200);
        int now = 0;
        int previous = -2;
        boolean turned = false;
        for (TutorialExamples.Beat beat : beats) {
            if (beat.at() > now) {
                k.idle(beat.at() - now);
                now = beat.at();
            }
            if (beat.turn()) {
                if (!turned) k.tell(40, CatalogScenes.anvilFace(k), "Turned over: the next part is on the other face");
                turned = true;
                continue;
            }
            if (beat.op() == previous) continue;
            previous = beat.op();
            ProcessProfile.Operation o = profile.operations().get(beat.op());
            if (o.after().isEmpty()) {
                k.tell(Math.min(60, INTERVAL * 3), CatalogScenes.anvilFace(k), "%1$s: %2$s, %3$s face", operation(o), kind(o), face(o));
            } else {
                k.tell(Math.min(70, INTERVAL * 3), CatalogScenes.anvilFace(k), "%1$s: %2$s, %3$s face, after %4$s", operation(o), kind(o), face(o),
                        after(profile, o));
            }
        }
        if (length > now) k.idle(length - now);
        k.good(60, CatalogScenes.anvilFace(k), "Every part done: shaped");

        // Quench for the profile's time.
        WorkpieceData shaped = TutorialExamples.shapeAll(placed, 7000, (piece, op) -> {});
        smith.play(SmithClip.TAKE, InteractionHand.OFF_HAND);
        k.idle(SmithClip.TAKE.contact);
        k.takeFromAnvil(smith, SceneKit.hammer());
        k.water(1);
        smith.ready(SmithClip.CARRY);
        smith.goTo(k.trough, 22);
        smith.ready(SmithClip.READY_TROUGH);
        CatalogScenes.quenchOnce(k, smith, SceneKit.hammer(), shaped);

        // Fittings, exactly as declared. The finished item is the shipped recipe's, else one this server makes this way.
        ItemStack made = TutorialExamples.madeThisWay(profile.id());
        ItemStack result = example.shippedRecipe() ? example.target() : made;
        List<ProcessState.Socket> sockets = example.sockets();
        if (sockets.isEmpty()) {
            k.finishFromTongs(smith, result);
            k.good(80, CatalogScenes.water(k), "Nothing to fit: finished as it leaves the water");
        } else {
            smith.ready(SmithClip.CARRY);
            smith.goTo(k.anvil, 22);
            smith.ready(SmithClip.READY_ANVIL);
            smith.play(SmithClip.PLACE, InteractionHand.OFF_HAND);
            k.idle(SmithClip.PLACE.contact);
            k.placeOnAnvil(smith, SceneKit.hammer());
            k.idle(10);
            for (int i = 0; i < sockets.size(); i++) {
                ProcessState.Socket socket = sockets.get(i);
                smith.act(SmithClip.FIT, InteractionHand.MAIN_HAND);
                k.fit(i, result);
                k.tell(50, CatalogScenes.anvilFace(k), "Fit the %1$s: %2$s", socketName(socket.name()), socket.display().getHoverName().getString());
                k.idle(40);
            }
            k.success(k.anvil);
            k.good(70, k.top(k.anvil), "The last fitting finishes it");
            if (!result.isEmpty()) {
                smith.play(SmithClip.COLLECT, InteractionHand.OFF_HAND);
                k.idle(SmithClip.COLLECT.contact);
                k.collectToHand(smith);
                k.idle(20);
            }
        }
        // The same closing text on every server (Ponder numbers its texts in order): the answer is its argument.
        k.note(100, "Made this way on this server: %1$s", made.isEmpty()
                ? I18n.get("tutorial.immersive_smithing.made_none") : made.getHoverName().getString());
    }

    // ------------------------------------------------------------------ names, from the game's own translations

    static String name(String profile) {
        String key = "process.immersive_smithing." + profile;
        return I18n.exists(key) ? I18n.get(key) : profile.replace('_', ' ');
    }

    private static String patterns(ProcessProfile profile) {
        List<String> names = new ArrayList<>();
        for (ResourceLocation pattern : profile.patterns()) {
            String key = "pattern." + pattern.getNamespace() + "." + pattern.getPath();
            names.add(I18n.exists(key) ? I18n.get(key) : pattern.getPath().replace('_', ' '));
        }
        return names.isEmpty() ? "-" : String.join(", ", names);
    }

    private static String operation(ProcessProfile.Operation o) {
        String key = "operation.immersive_smithing." + o.region();
        return I18n.exists(key) ? I18n.get(key) : o.region().replace('_', ' ');
    }

    private static String kind(ProcessProfile.Operation o) {
        String key = "kind.immersive_smithing." + o.kind().name().toLowerCase(Locale.ROOT);
        return I18n.exists(key) ? I18n.get(key) : o.kind().name().toLowerCase(Locale.ROOT);
    }

    private static String face(ProcessProfile.Operation o) {
        String key = "face.immersive_smithing." + o.face().name().toLowerCase(Locale.ROOT);
        return I18n.exists(key) ? I18n.get(key) : o.face().name().toLowerCase(Locale.ROOT);
    }

    private static String after(ProcessProfile profile, ProcessProfile.Operation o) {
        List<String> names = new ArrayList<>();
        for (String id : o.after()) {
            int index = profile.operationIndex(id);
            names.add(index >= 0 ? operation(profile.operations().get(index)) : id.replace('_', ' '));
        }
        return String.join(", ", names);
    }

    private static String socketName(String socket) {
        String key = "socket.immersive_smithing." + socket;
        return I18n.exists(key) ? I18n.get(key) : socket;
    }

    private AtlasScenes() {}
}
