package me.phoenixra.multiversion.gradle.stonecutter;

import dev.kikugie.stonecutter.build.task.StonecutterGenerateTask;
import dev.kikugie.stonecutter.build.task.StonecutterMergeTask;
import dev.kikugie.stonecutter.controller.StonecutterControllerExtension;
import me.phoenixra.multiversion.gradle.common.framework.StonecutterInfo;
import me.phoenixra.multiversion.gradle.stonecutter.tools.BuildTasksTool;
import me.phoenixra.multiversion.gradle.stonecutter.tools.renames.RenameRecord;
import me.phoenixra.multiversion.gradle.stonecutter.tools.renames.RenameSourcesTask;
import me.phoenixra.multiversion.gradle.stonecutter.tools.renames.RenameBackwardsTask;
import me.phoenixra.multiversion.gradle.stonecutter.tools.renames.RenamesList;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.api.tasks.TaskContainer;
import org.gradle.api.tasks.TaskProvider;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Implementation for Stonecutter tools
 */
public final class StonecutterHandler {
    private StonecutterHandler() {
    }


    static List<BuildTasksTool.Node> nodes(Project controller) {
        return controllerOf(controller, "buildTasks { }").getTree().getNodes().stream()
                .map(node -> new BuildTasksTool.Node(node.getBranch().getId(), node.getMetadata().getVersion(),
                        node.getProject().getPath()))
                .toList();
    }


    static void doRenames(Project controller, Supplier<RenamesList> renames) {
        StonecutterControllerExtension stonecutter = controllerOf(controller, "renames { }");
        if (StonecutterInfo.isBefore010()) {
            throw new GradleException("renames { } needs Stonecutter 0.10 or newer, and this build has "
                    + StonecutterInfo.stonecutterVersion() + ". The renames run after a task Stonecutter has from 0.10 on.");
        }
        controller.afterEvaluate(evaluated -> {
            RenamesList list = renames.get();
            stonecutter.parameters(node -> {
                String version = node.getCurrent().getVersion();
                for (RenameRecord rename : list) {
                    for (RenameRecord.Replacement replacement : rename.replacements(list.nameIn(rename, version))) {
                        String name = replacement.quotedName();
                        node.getReplacements().regex(rename.isValidFor(version),
                                regex -> regex.replace(replacement.oldPattern(), name, replacement.newPattern(), name));
                    }
                }
            });
            String active = stonecutter.getActive().getVersion();
            List<String> versions = stonecutter.getTree().getNodes().stream()
                    .map(node -> node.getMetadata().getVersion()).distinct().toList();
            Set<String> onActive = stonecutter.getTree().getNodes().stream()
                    .filter(node -> node.getMetadata().getVersion().equals(active))
                    .map(node -> node.getBranch().getId()).collect(Collectors.toSet());
            Map<String, List<TaskProvider<RenameBackwardsTask>>> checks = new HashMap<>();
            stonecutter.getTree().getNodes().forEach(node -> {
                String version = node.getMetadata().getVersion();
                TaskContainer tasks = node.getProject().getTasks();
                tasks.withType(StonecutterGenerateTask.class).configureEach(task -> {
                    task.getInputs().property("multiversionRenames", list.signature(version));
                    task.doLast(new RenameSourcesTask(list, version));
                });
                checks.computeIfAbsent(version, each -> new ArrayList<>()).add(tasks.register("checkRenamesComeBack",
                        RenameBackwardsTask.class, check -> {
                            check.setDescription("Checks that a switch to Minecraft " + version
                                    + " and back would leave every source as it is");
                            check.getRenames().set(list);
                            check.getMinecraftVersion().set(version);
                            check.getActiveVersion().set(active);
                            check.getVersions().set(onActive.contains(node.getBranch().getId()) ? List.of(active) : versions);
                            check.getSources().from((Callable<Object>) () -> tasks.withType(StonecutterGenerateTask.class)
                                    .stream().map(StonecutterGenerateTask::getProcessable).toList());
                        }));
            });
            stonecutter.getTree().getNodes().forEach(node -> node.getProject().getTasks()
                    .withType(StonecutterMergeTask.class)
                    .configureEach(merge -> merge.dependsOn(checks.get(node.getMetadata().getVersion()))));
        });
    }

    private static StonecutterControllerExtension controllerOf(Project project, String block) {
        if (project.getExtensions().findByName("stonecutter") instanceof StonecutterControllerExtension controller) {
            return controller;
        }
        throw new GradleException(block + " goes in stonecutter.gradle, the project of Stonecutter's controller, not in "
                + project);
    }
}
