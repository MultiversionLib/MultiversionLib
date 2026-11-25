package me.phoenixra.multiversion.gradle.stonecutter.tools;

import org.gradle.api.GradleException;
import org.gradle.api.Task;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.TaskContainer;
import org.gradle.api.tasks.TaskProvider;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;


public abstract class BuildTasksTool {
    public static final String GROUP = "build-multiversion";
    private final Map<String, String> branchTasks = new LinkedHashMap<>();


    public BuildTasksTool() {
        getDefaultTask().convention("build");
    }


    public abstract Property<@NotNull String> getDefaultTask();


    public void branchTask(String branch, String task) {
        branchTasks.put(branch, task);
    }

    public void registerTasks(TaskContainer tasks, List<Node> nodes) {
        Map<String, List<Node>> byVersion = new LinkedHashMap<>();
        nodes.forEach(node -> byVersion.computeIfAbsent(node.version(), version -> new ArrayList<>()).add(node));
        Set<String> branches = nodes.stream().map(Node::branch).collect(Collectors.toCollection(TreeSet::new));
        List<TaskProvider<Task>> versionTasks = new ArrayList<>();
        byVersion.forEach((version, versionNodes) -> versionTasks.add(tasks.register(version, task -> {
            task.setGroup(GROUP);
            task.setDescription("Builds every branch for Minecraft " + version);
            task.dependsOn((Callable<List<String>>) () -> pathsOf(versionNodes, branches));
        })));
        tasks.register("buildAll", task -> {
            task.setGroup(GROUP);
            task.setDescription("Builds every branch for every Minecraft version");
            task.dependsOn(versionTasks);
        });
    }

    private List<String> pathsOf(List<Node> nodes, Set<String> branches) {
        for (String branch : branchTasks.keySet()) {
            if (!branches.contains(branch)) {
                throw new GradleException("buildTasks { }: Stonecutter's tree has no branch " + branch + ". It has "
                        + String.join(", ", branches) + ".");
            }
        }
        return nodes.stream()
                .map(node -> node.path() + ":" + branchTasks.getOrDefault(node.branch(), getDefaultTask().get()))
                .toList();
    }


    public record Node(String branch, String version, String path) { }
}