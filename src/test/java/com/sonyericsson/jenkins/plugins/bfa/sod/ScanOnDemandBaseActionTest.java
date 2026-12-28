/*
 * The MIT License
 *
 * Copyright 2014 Sony Mobile Communications AB. All rights reserved.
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
package com.sonyericsson.jenkins.plugins.bfa.sod;

import org.htmlunit.html.HtmlPage;
import com.sonyericsson.jenkins.plugins.bfa.PluginImpl;
import com.sonyericsson.jenkins.plugins.bfa.model.FailureCause;
import com.sonyericsson.jenkins.plugins.bfa.model.FailureCauseBuildAction;
import com.sonyericsson.jenkins.plugins.bfa.model.FailureCauseMatrixBuildAction;
import com.sonyericsson.jenkins.plugins.bfa.model.indication.BuildLogIndication;
import com.sonyericsson.jenkins.plugins.bfa.model.ScannerJobProperty;
import com.sonyericsson.jenkins.plugins.bfa.Messages;
import com.sonyericsson.jenkins.plugins.bfa.test.utils.PrintToLogBuilder;
import com.sonyericsson.jenkins.plugins.bfa.test.utils.Whitebox;
import hudson.matrix.Axis;
import hudson.matrix.AxisList;
import hudson.matrix.MatrixBuild;
import hudson.matrix.MatrixProject;
import hudson.matrix.MatrixRun;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.model.Item;
import hudson.model.Result;
import hudson.security.GlobalMatrixAuthorizationStrategy;
import hudson.security.SecurityRealm;

import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import jenkins.model.Jenkins;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.Actions;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.MockBuilder;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

//CS IGNORE MagicNumber FOR NEXT 200 LINES. REASON: TestData.

/**
 * Tests for {@link ScanOnDemandBaseAction}.
 * @author Shemeer Sulaiman &lt;shemeer.x.sulaiman@sonymobile.com&gt;
 */
@WithJenkins
class ScanOnDemandBaseActionTest {

    private static final String TO_PRINT = "ERROR";

    /**
     * Tests for performScanMethod by passing failed build.
     *
     * @param j
     *
     * @throws Exception if so.
     */
    @Test
    void testPerformScanFailedProject(JenkinsRule j) throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project.getBuildersList().add(new PrintToLogBuilder(TO_PRINT));
        project.getBuildersList().add(new MockBuilder(Result.FAILURE));
        Future<FreeStyleBuild> future = project.scheduleBuild2(0);
        FreeStyleBuild build = future.get(10, TimeUnit.SECONDS);
        if (build.getAction(FailureCauseBuildAction.class) != null) {
            build.getActions().remove(build.getAction(FailureCauseBuildAction.class));
        }
        assertNull(build.getAction(FailureCauseBuildAction.class));
        j.assertBuildStatus(Result.FAILURE, build);
        j.createWebClient().getPage(project, "scan-on-demand/nonscanned/performScan");
        ScanOnDemandQueue.shutdown();
        assertNotNull(build.getAction(FailureCauseBuildAction.class));

    }

    /**
     * Tests for performScanMethod by passing sucess build.
     *
     * @param j
     *
     * @throws Exception if so.
     */
    @Test
    void testPerformScanSuccessProject(JenkinsRule j) throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project.getBuildersList().add(new MockBuilder(Result.SUCCESS));
        Future<FreeStyleBuild> future = project.scheduleBuild2(0);
        FreeStyleBuild build = future.get(10, TimeUnit.SECONDS);
        if (build.getAction(FailureCauseBuildAction.class) != null) {
            build.getActions().remove(build.getAction(FailureCauseBuildAction.class));
        }
        assertNull(build.getAction(FailureCauseBuildAction.class));
        j.assertBuildStatus(Result.SUCCESS, build);
        j.createWebClient().getPage(project, "scan-on-demand/nonscanned/performScan");
        ScanOnDemandQueue.shutdown();
        assertNull(build.getAction(FailureCauseBuildAction.class));
    }

    /**
     * Tests that the action is visible on the project page only when the user has the correct permissions.
     *
     * @param j
     *
     * @throws Exception if problemos
     * @see ScanOnDemandBaseAction#hasPermission()
     */
    @Test
    void testShouldOnlyShowWhenHasPermission(JenkinsRule j) throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();

        SecurityRealm securityRealm = j.createDummySecurityRealm();
        Jenkins.get().setSecurityRealm(securityRealm);
        GlobalMatrixAuthorizationStrategy strategy = new GlobalMatrixAuthorizationStrategy();
        strategy.add(Jenkins.READ, "anonymous");
        strategy.add(Item.CONFIGURE, "bobby");
        strategy.add(Item.READ, "bobby");
        strategy.add(Jenkins.READ, "bobby");
        strategy.add(Item.READ, "alice");
        strategy.add(Jenkins.READ, "alice");
        Jenkins.get().setAuthorizationStrategy(strategy);


        JenkinsRule.WebClient client = j.createWebClient();

        HtmlPage page = client.login("alice").getPage(project);
        assertFalse(Actions.hasAction(page, Messages.FailureScan_DisplayName()), "Alice can see the link!");

        //then test the opposite

        client = client.login("bobby");
        page = client.getPage(project);
        assertTrue(Actions.hasAction(page, Messages.FailureScan_DisplayName()));
    }

    /**
     * Tests that the action is visible on the project page only when scanning is enabled.
     *
     * @param j
     *
     * @throws Exception if problemos
     */
    @Test
    void testShouldOnlyShowWhenScanningIsEnabled(JenkinsRule j) throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project = (FreeStyleProject)j.configRoundtrip((Item)project);

        JenkinsRule.WebClient client = j.createWebClient();

        //Assert visible
        HtmlPage page = client.getPage(project);
        assertTrue(Actions.hasAction(page, Messages.FailureScan_DisplayName()));

        //Assert gone when disabled
        project.removeProperty(ScannerJobProperty.class);
        project.addProperty(new ScannerJobProperty(true));
        //Just check it in case...
        assertFalse(PluginImpl.shouldScan(project));

        HtmlPage finalPage = client.getPage(project);
        assertFalse(Actions.hasAction(finalPage, Messages.FailureScan_DisplayName()), "We can see the link!");
    }

    /**
     * Tests that rescanning a matrix build rescans its configurations and recreates the aggregated action.
     *
     * @param j
     *
     * @throws Exception if so.
     */
    @Test
    void testRescanMatrixBuild(JenkinsRule j) throws Exception {
        MatrixProject project = j.createProject(MatrixProject.class, "matrix");
        project.setAxes(new AxisList(new Axis("Axel", "Foley", "Rose")));
        project.getBuildersList().add(new MockBuilder(Result.FAILURE));
        MatrixBuild build = j.buildAndAssertStatus(Result.FAILURE, project);
        FailureCauseMatrixBuildAction original = build.getAction(FailureCauseMatrixBuildAction.class);
        assertNotNull(original);

        PluginImpl.getInstance().getKnowledgeBase().addCause(new FailureCause(null, "Simulated", "A failure", "",
                null, "category", List.of(new BuildLogIndication(".*Simulating.*")), null));
        // other tests in this JVM shut the queue down, so make sure a new one is created
        Whitebox.setInternalState(ScanOnDemandQueue.class, "instance", (Object)null);
        j.createWebClient().getPage(project, "scan-on-demand/all/performScan");

        long deadline = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(1);
        FailureCauseMatrixBuildAction action = build.getAction(FailureCauseMatrixBuildAction.class);
        while (action == null || action == original) {
            assertTrue(System.currentTimeMillis() < deadline, "The build was not rescanned");
            Thread.sleep(100);
            action = build.getAction(FailureCauseMatrixBuildAction.class);
        }
        List<MatrixRun> runs = action.getRunsWithAction();
        assertEquals(2, runs.size());
        for (MatrixRun run : runs) {
            assertEquals("Simulated",
                    run.getAction(FailureCauseBuildAction.class).getFoundFailureCauses().get(0).getName());
        }
    }
}
