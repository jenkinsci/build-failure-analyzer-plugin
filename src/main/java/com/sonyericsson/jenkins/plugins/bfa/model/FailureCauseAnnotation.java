/*
 * The MIT License
 *
 * Copyright 2026 Jenkins project contributors.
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

package com.sonyericsson.jenkins.plugins.bfa.model;

import com.sonyericsson.jenkins.plugins.bfa.Messages;
import com.sonyericsson.jenkins.plugins.bfa.PluginImpl;
import com.sonyericsson.jenkins.plugins.bfa.model.indication.FoundIndication;
import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.matrix.MatrixRun;
import hudson.model.Actionable;
import hudson.model.Job;
import hudson.model.Run;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import jenkins.management.Badge;
import jenkins.model.Jenkins;
import jenkins.model.annotations.Annotation;
import jenkins.model.annotations.AnnotationFactory;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;

/**
 * An identified problem of a build, shown in the annotations card of the new job and build pages.
 */
@Restricted(NoExternalUse.class)
public class FailureCauseAnnotation extends Annotation {

    private static final Logger LOGGER = Logger.getLogger(FailureCauseAnnotation.class.getName());

    private final FoundFailureCause cause;
    private final FailureCauseDisplayData.Links links;
    private final boolean foundElsewhere;

    /**
     * Constructor.
     *
     * @param object the job or build the annotation is shown on.
     * @param cause the identified cause.
     * @param links the build the cause was found in.
     * @param foundElsewhere whether that build is not the one the annotation is shown on.
     */
    FailureCauseAnnotation(@NonNull Actionable object, @NonNull FoundFailureCause cause,
                           @CheckForNull FailureCauseDisplayData.Links links, boolean foundElsewhere) {
        super(object);
        this.cause = cause;
        this.links = links;
        this.foundElsewhere = foundElsewhere;
    }

    /**
     * The identified cause.
     *
     * @return the cause.
     */
    public FoundFailureCause getCause() {
        return cause;
    }

    /**
     * The build the cause was found in, when it is not the build the annotation is shown on, such as a downstream
     * build, a matrix configuration, or the last completed build of a job.
     *
     * @return the build the cause was found in, or null.
     */
    @CheckForNull
    public FailureCauseDisplayData.Links getFoundIn() {
        if (foundElsewhere && links != null && links.getBuildUrl() != null) {
            return links;
        }
        return null;
    }

    /**
     * The description of the cause, formatted by the markup formatter.
     *
     * @return HTML, or null when the cause has no description.
     */
    @CheckForNull
    public String getDescriptionHtml() {
        return translate(cause.getDescription());
    }

    /**
     * Links to the lines of the console log that indicate the cause.
     *
     * @return the indications, empty when the build is unknown.
     */
    @NonNull
    public List<IndicationLink> getIndicationLinks() {
        List<IndicationLink> result = new ArrayList<>();
        if (links == null || links.getBuildUrl() == null) {
            return result;
        }
        int index = 1;
        for (FoundIndication indication : cause.getIndications()) {
            String matching = indication.getMatchingString();
            String text;
            if (matching == null || matching.isBlank()) {
                text = Messages.FailureCauseAnnotation_Indication(index);
            } else {
                text = indication.getFirstMatchingLine();
            }
            result.add(new IndicationLink(text,
                    links.getBuildUrl() + "consoleFull#" + indication.getMatchingHash() + cause.getId()));
            index++;
        }
        return result;
    }

    @NonNull
    @Override
    public String getDisplayName() {
        return cause.getName();
    }

    @NonNull
    @Override
    public Badge.Severity getSeverity() {
        return Badge.Severity.DANGER;
    }

    /**
     * Formats text with the markup formatter.
     *
     * @param text the text.
     * @return HTML, or null when there is no text.
     */
    @CheckForNull
    static String translate(@CheckForNull String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Jenkins.get().getMarkupFormatter().translate(text);
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Failed to format the description of a failure cause", e);
            return null;
        }
    }

    /**
     * The identified problems of a build, or of the last completed build of a job.
     *
     * @param object the job or build to show the annotations on.
     * @param run the build to find the problems of.
     * @return the annotations, empty when the build was not scanned.
     */
    @NonNull
    static List<Annotation> identifiedProblems(@NonNull Actionable object, @NonNull Run<?, ?> run) {
        List<FailureCauseDisplayData> roots = new ArrayList<>();
        FailureCauseBuildAction action = run.getAction(FailureCauseBuildAction.class);
        if (action != null) {
            roots.add(action.getFailureCauseDisplayData());
        }
        FailureCauseMatrixBuildAction matrixAction = run.getAction(FailureCauseMatrixBuildAction.class);
        if (matrixAction != null) {
            for (MatrixRun matrixRun : matrixAction.getRunsWithAction()) {
                roots.add(FailureCauseMatrixBuildAction.getFailureCauseDisplayData(matrixRun));
            }
        }
        if (action == null && matrixAction == null) {
            return List.of();
        }
        List<Annotation> annotations = new ArrayList<>();
        for (FailureCauseDisplayData root : roots) {
            collect(object, run, root, annotations, 0);
        }
        if (annotations.isEmpty() && PluginImpl.getInstance().isNoCausesEnabled()) {
            annotations.add(new NoFailureCauseAnnotation(object));
        }
        return annotations;
    }

    /**
     * Adds the causes of a build and its downstream builds.
     *
     * @param object the job or build to show the annotations on.
     * @param run the build the annotations are about.
     * @param data the causes of a build and its downstream builds.
     * @param annotations where to add the annotations.
     * @param depth how deep in the downstream builds data is.
     */
    private static void collect(Actionable object, Run<?, ?> run, FailureCauseDisplayData data,
                                List<Annotation> annotations, int depth) {
        FailureCauseDisplayData.Links links = data.getLinks();
        boolean elsewhere = object != run || depth > 0
                || links != null && links.getBuildUrl() != null && !links.getBuildUrl().equals(run.getUrl());
        if (data.getFoundFailureCauses() != null) {
            for (FoundFailureCause cause : data.getFoundFailureCauses()) {
                annotations.add(new FailureCauseAnnotation(object, cause, links, elsewhere));
            }
        }
        for (FailureCauseDisplayData downstream : data.getDownstreamFailureCauses()) {
            collect(object, run, downstream, annotations, depth + 1);
        }
    }

    /**
     * A link to a line of the console log that indicates a cause.
     */
    public static final class IndicationLink {
        private final String text;
        private final String url;

        /**
         * Constructor.
         *
         * @param text the matching line.
         * @param url the URL of the line, relative to the root URL.
         */
        IndicationLink(String text, String url) {
            this.text = text;
            this.url = url;
        }

        /**
         * The matching line.
         *
         * @return the text.
         */
        public String getText() {
            return text;
        }

        /**
         * The URL of the line, relative to the root URL.
         *
         * @return the URL.
         */
        public String getUrl() {
            return url;
        }
    }

    /**
     * Shows the identified problems of a build on the new build page.
     */
    @Extension
    public static final class RunFactory extends AnnotationFactory<Run> {
        @Override
        public Class<Run> type() {
            return Run.class;
        }

        @NonNull
        @Override
        public List<? extends Annotation> createFor(@NonNull Run target) {
            return identifiedProblems(target, target);
        }
    }

    /**
     * Shows the identified problems of the last completed build of a job on the new job page.
     */
    @Extension
    public static final class JobFactory extends AnnotationFactory<Job> {
        @Override
        public Class<Job> type() {
            return Job.class;
        }

        @NonNull
        @Override
        public List<? extends Annotation> createFor(@NonNull Job target) {
            Run<?, ?> build = target.getLastCompletedBuild();
            if (build == null) {
                return List.of();
            }
            return identifiedProblems(target, build);
        }
    }
}
