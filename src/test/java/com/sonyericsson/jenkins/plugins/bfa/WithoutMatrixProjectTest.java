package com.sonyericsson.jenkins.plugins.bfa;

import com.sonyericsson.jenkins.plugins.bfa.model.FailureCause;
import com.sonyericsson.jenkins.plugins.bfa.model.FailureCauseBuildAction;
import com.sonyericsson.jenkins.plugins.bfa.model.FoundFailureCause;
import com.sonyericsson.jenkins.plugins.bfa.model.indication.BuildLogIndication;
import com.sonyericsson.jenkins.plugins.bfa.model.indication.Indication;
import com.sonyericsson.jenkins.plugins.bfa.sod.ScanOnDemandQueue;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.model.Result;
import hudson.model.Run;
import hudson.model.TaskListener;
import hudson.util.FormValidation;
import org.jenkinsci.plugins.tokenmacro.TokenMacro;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.jenkinsci.plugins.workflow.job.WorkflowRun;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.MockBuilder;
import org.jvnet.hudson.test.junit.jupiter.RealJenkinsExtension;

import java.util.List;
import java.util.stream.Collectors;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests that the plugin works when the matrix-project plugin is not installed.
 * Nothing in this class may refer to <code>hudson.matrix</code> types.
 */
class WithoutMatrixProjectTest {

    private static final String CAUSE_NAME = "Simulated";

    /**
     * A Jenkins without matrix-project, and without the test dependencies that require it.
     */
    @RegisterExtension
    private final RealJenkinsExtension jenkins = new RealJenkinsExtension()
            .omitPlugins("matrix-project", "mq-notifier", "parameterized-trigger");

    /**
     * The plugin is active and its indication types are registered.
     *
     * @throws Throwable if so.
     */
    @Test
    void testPluginLoads() throws Throwable {
        jenkins.then(WithoutMatrixProjectTest::pluginLoads);
    }

    /**
     * Pipeline and freestyle builds are scanned, and their pages render.
     *
     * @throws Throwable if so.
     */
    @Test
    void testScanBuilds() throws Throwable {
        jenkins.then(WithoutMatrixProjectTest::scanBuilds);
    }

    /**
     * Builds can be scanned on demand.
     *
     * @throws Throwable if so.
     */
    @Test
    void testScanOnDemand() throws Throwable {
        jenkins.then(WithoutMatrixProjectTest::scanOnDemand);
    }

    /**
     * An indication can be tested against the log of a build given by URL.
     *
     * @throws Throwable if so.
     */
    @Test
    void testMatchTextFromUrl() throws Throwable {
        jenkins.then(WithoutMatrixProjectTest::matchTextFromUrl);
    }

    /**
     * The token macro can be expanded.
     *
     * @throws Throwable if so.
     */
    @Test
    void testTokenMacro() throws Throwable {
        jenkins.then(WithoutMatrixProjectTest::tokenMacro);
    }

    /**
     * Failed tests are reported as causes.
     *
     * @throws Throwable if so.
     */
    @Test
    void testFailedTestsAreCauses() throws Throwable {
        jenkins.then(WithoutMatrixProjectTest::failedTestsAreCauses);
    }

    private static void addCause() throws Exception {
        PluginImpl.getInstance().getKnowledgeBase().addCause(new FailureCause(null, CAUSE_NAME, "A failure", "",
                null, "category", List.of(new BuildLogIndication(".*Simulating.*")), null));
    }

    private static FreeStyleBuild failingBuild(JenkinsRule r, String name) throws Exception {
        FreeStyleProject project = r.createFreeStyleProject(name);
        project.getBuildersList().add(new MockBuilder(Result.FAILURE));
        return r.buildAndAssertStatus(Result.FAILURE, project);
    }

    private static List<String> causeNames(Run<?, ?> run) {
        FailureCauseBuildAction action = run.getAction(FailureCauseBuildAction.class);
        assertNotNull(action, "Build was not scanned");
        return action.getFoundFailureCauses().stream().map(FoundFailureCause::getName).collect(Collectors.toList());
    }

    private static void pluginLoads(JenkinsRule r) {
        assertNull(r.jenkins.getPlugin("matrix-project"));
        assertTrue(r.jenkins.getPluginManager().getFailedPlugins().isEmpty(),
                () -> r.jenkins.getPluginManager().getFailedPlugins().toString());
        assertTrue(r.jenkins.getPluginManager().getPlugin("build-failure-analyzer").isActive());
        List<String> indications = Indication.IndicationDescriptor.getAll().stream()
                .map(descriptor -> descriptor.clazz.getSimpleName()).collect(Collectors.toList());
        assertThat(indications, hasItem("BuildLogIndication"));
        assertThat(indications, hasItem("MultilineBuildLogIndication"));
    }

    private static void scanBuilds(JenkinsRule r) throws Exception {
        addCause();
        WorkflowJob pipeline = r.createProject(WorkflowJob.class, "pipeline");
        pipeline.setDefinition(new CpsFlowDefinition("echo 'Simulating'\nerror 'failed'", true));
        WorkflowRun run = r.buildAndAssertStatus(Result.FAILURE, pipeline);
        assertThat(causeNames(run), hasItem(CAUSE_NAME));

        FreeStyleBuild build = failingBuild(r, "freestyle");
        assertThat(causeNames(build), hasItem(CAUSE_NAME));

        try (JenkinsRule.WebClient client = r.createWebClient()) {
            assertThat(client.getPage(build).getWebResponse().getContentAsString(), containsString(CAUSE_NAME));
            client.getPage(build.getParent());
        }
    }

    private static void scanOnDemand(JenkinsRule r) throws Exception {
        FreeStyleBuild build = failingBuild(r, "freestyle");
        build.getActions().remove(build.getAction(FailureCauseBuildAction.class));
        addCause();
        try (JenkinsRule.WebClient client = r.createWebClient()) {
            client.getPage(build.getParent(), "scan-on-demand");
            client.getPage(build.getParent(), "scan-on-demand/nonscanned/performScan");
        }
        ScanOnDemandQueue.shutdown();
        assertThat(causeNames(build), hasItem(CAUSE_NAME));
    }

    private static void matchTextFromUrl(JenkinsRule r) throws Exception {
        FreeStyleBuild build = failingBuild(r, "freestyle");
        BuildLogIndication.BuildLogIndicationDescriptor descriptor =
                r.jenkins.getDescriptorByType(BuildLogIndication.BuildLogIndicationDescriptor.class);
        FormValidation found = descriptor.doMatchText(".*Simulating.*", r.getURL() + build.getUrl(), true);
        assertEquals(FormValidation.Kind.OK, found.kind, found.getMessage());
        FormValidation missing = descriptor.doMatchText(".*Simulating.*", r.getURL() + "job/missing/1/", true);
        assertEquals(FormValidation.Kind.ERROR, missing.kind, missing.getMessage());
    }

    private static void tokenMacro(JenkinsRule r) throws Exception {
        addCause();
        FreeStyleBuild build = failingBuild(r, "freestyle");
        String text = TokenMacro.expandAll(build, null, TaskListener.NULL, "${BUILD_FAILURE_ANALYZER}");
        assertThat(text, containsString(CAUSE_NAME));
    }

    private static void failedTestsAreCauses(JenkinsRule r) throws Exception {
        PluginImpl.getInstance().setTestResultParsingEnabled(true);
        WorkflowJob pipeline = r.createProject(WorkflowJob.class, "pipeline");
        pipeline.setDefinition(new CpsFlowDefinition("node {\n"
                + "  writeFile file: 'result.xml', text: '<testsuite name=\"s\"><testcase classname=\"c\""
                + " name=\"myTest\"><failure message=\"boom\">trace</failure></testcase></testsuite>'\n"
                + "  junit 'result.xml'\n"
                + "}", true));
        WorkflowRun run = r.buildAndAssertStatus(Result.UNSTABLE, pipeline);
        assertThat(causeNames(run), hasItem("myTest"));
    }
}
