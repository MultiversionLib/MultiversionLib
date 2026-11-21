package me.phoenixra.multiversion.gradle.common;

import org.gradle.api.Project;

import javax.inject.Inject;

public class CommonTools {
    private final Project project;

    @Inject
    public CommonTools(Project project) {
        this.project = project;
    }

}
