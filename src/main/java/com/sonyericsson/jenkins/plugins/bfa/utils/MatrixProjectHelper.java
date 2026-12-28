/*
 * The MIT License
 *
 * Copyright 2026 Robert Sandell. All rights reserved.
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package com.sonyericsson.jenkins.plugins.bfa.utils;

import com.sonyericsson.jenkins.plugins.bfa.FailureCauseMatrixAggregator;
import com.sonyericsson.jenkins.plugins.bfa.model.FailureCauseMatrixBuildAction;
import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.matrix.MatrixBuild;
import hudson.matrix.MatrixProject;
import hudson.model.Item;
import hudson.model.Job;
import hudson.model.Run;
import jenkins.model.Jenkins;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;

import java.util.Collections;
import java.util.List;

/**
 * Access to the optional matrix-project plugin, safe to call whether it is installed or not.
 * <p>
 * All code that uses <code>hudson.matrix</code> types is in the nested class {@link Matrix}, which is only loaded when
 * the plugin is installed. Referring to those types anywhere else, even in a method that is never called, can make the
 * containing class fail to load without the plugin.
 */
@Restricted(NoExternalUse.class)
public final class MatrixProjectHelper {

    private MatrixProjectHelper() {
    }

    private static boolean isInstalled() {
        return Jenkins.get().getPlugin("matrix-project") != null;
    }

    /**
     * If the object is a matrix project.
     *
     * @param item the object to check.
     * @return true if so.
     */
    public static boolean isMatrixProject(@CheckForNull Object item) {
        return isInstalled() && Matrix.isProject(item);
    }

    /**
     * If the run is the parent build of a matrix project.
     *
     * @param run the run to check.
     * @return true if so.
     */
    public static boolean isMatrixBuild(@NonNull Run<?, ?> run) {
        return isInstalled() && Matrix.isBuild(run);
    }

    /**
     * The runs of the configurations that were built as part of a matrix build.
     *
     * @param build the matrix build.
     * @return the runs, empty if the build is not a matrix build.
     */
    @NonNull
    public static List<? extends Run<?, ?>> getRuns(@NonNull Run<?, ?> build) {
        if (isMatrixBuild(build)) {
            return Matrix.getRuns(build);
        }
        return Collections.emptyList();
    }

    /**
     * Gets a configuration of a matrix project.
     *
     * @param project the matrix project.
     * @param name the name of the configuration.
     * @return the configuration, or null if there is none with that name or the item is not a matrix project.
     */
    @CheckForNull
    public static Job<?, ?> getConfiguration(@CheckForNull Item project, @NonNull String name) {
        if (isMatrixProject(project)) {
            return Matrix.getConfiguration(project, name);
        }
        return null;
    }

    /**
     * Adds the action that aggregates the failure causes of the configurations to a matrix build.
     * Does nothing if the build is not a matrix build.
     *
     * @param build the matrix build.
     */
    public static void addMatrixAction(@NonNull Run<?, ?> build) {
        if (isMatrixBuild(build)) {
            Matrix.addAction(build);
        }
    }

    /**
     * The code that needs the matrix-project plugin.
     */
    private static final class Matrix {

        private static boolean isProject(Object item) {
            return item instanceof MatrixProject;
        }

        private static boolean isBuild(Run<?, ?> run) {
            return run instanceof MatrixBuild;
        }

        private static List<? extends Run<?, ?>> getRuns(Run<?, ?> build) {
            return FailureCauseMatrixAggregator.getRuns((MatrixBuild)build);
        }

        private static Job<?, ?> getConfiguration(Item project, String name) {
            return ((MatrixProject)project).getItem(name);
        }

        private static void addAction(Run<?, ?> build) {
            MatrixBuild matrixBuild = (MatrixBuild)build;
            matrixBuild.addAction(new FailureCauseMatrixBuildAction(matrixBuild,
                    FailureCauseMatrixAggregator.getRuns(matrixBuild)));
        }
    }
}
