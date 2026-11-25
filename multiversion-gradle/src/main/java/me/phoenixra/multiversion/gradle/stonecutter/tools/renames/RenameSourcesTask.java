package me.phoenixra.multiversion.gradle.stonecutter.tools.renames;

import dev.kikugie.stonecutter.build.task.StonecutterGenerateTask;
import org.gradle.api.Action;
import org.gradle.api.GradleException;
import org.gradle.api.Task;
import org.jspecify.annotations.NonNull;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class RenameSourcesTask implements Action<Task> {
    private static final Set<String> SOURCES = Set.of("java", "kt", "groovy", "scala");
    private final RenamesList renames;
    private final String version;

    public RenameSourcesTask(RenamesList renames, String version) {
        this.renames = renames;
        this.version = version;
    }

    @Override
    public void execute(@NonNull Task task) {
        StonecutterGenerateTask generate = (StonecutterGenerateTask) task;
        Path destination = generate.getDestination().get().getAsFile().toPath();
        Set<File> processable = generate.getProcessable().getFiles();
        Map<File, Path> copies = new LinkedHashMap<>();
        Map<File, String> packages = new HashMap<>();
        Map<String, Set<String>> classes = new HashMap<>();
        generate.getSourceRoots().get().forEach((name, root) -> {
            for (File source : processable) {
                if (source.toPath().startsWith(root.toPath())) {
                    Path relative = root.toPath().relativize(source.toPath());
                    String inPackage = relative.getParent() == null ? ""
                            : relative.getParent().toString().replace(File.separatorChar, '.') + ".";
                    copies.put(source, destination.resolve(name).resolve(relative));
                    packages.put(source, inPackage);
                    int dot = source.getName().lastIndexOf('.');
                    if (dot > 0 && SOURCES.contains(source.getName().substring(dot + 1))) {
                        classes.computeIfAbsent(inPackage, each -> new HashSet<>())
                                .add(inPackage + source.getName().substring(0, dot));
                    }
                }
            }
        });
        copies.forEach((source, copy) -> rename(source, copy, classes.getOrDefault(packages.get(source), Set.of())));
    }

    private void rename(File source, Path file, Set<String> packageClasses) {
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            String text = Files.readString(file);
            String renamed = renames.apply(text, version, packageClasses, CommentStyle.of(file.getFileName().toString()));
            if (!renamed.equals(text)) {
                Files.writeString(file, renamed);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (IllegalStateException clash) {
            throw new GradleException(source + ": " + clash.getMessage());
        }
    }
}