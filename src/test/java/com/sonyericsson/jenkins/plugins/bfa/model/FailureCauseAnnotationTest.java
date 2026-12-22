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

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import com.sonyericsson.jenkins.plugins.bfa.BuildFailureScannerHudsonTest;
import com.sonyericsson.jenkins.plugins.bfa.model.indication.BuildLogIndication;
import com.sonyericsson.jenkins.plugins.bfa.test.utils.PrintToLogBuilder;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.model.Result;
import hudson.model.User;
import java.util.List;
import java.util.Map;
import jenkins.model.experimentalflags.UserExperimentalFlagsProperty;
import org.htmlunit.html.DomNode;
import org.htmlunit.html.HtmlPage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.MockBuilder;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

/**
 * Tests the identified problems in the annotations card of the new job and build pages.
 */
@WithJenkins
class FailureCauseAnnotationTest {

    private static final String NEW_BUILD_PAGE_DEFAULT = "new-build-page.flag.defaultValue";
    private static final String CLASSIC_HEADING = "Identified problems";
    private static final String CLASSIC_USER = "classic";

    private JenkinsRule j;

    @BeforeEach
    void setUp(JenkinsRule rule) {
        j = rule;
    }

    @AfterEach
    void tearDown() {
        System.clearProperty(NEW_BUILD_PAGE_DEFAULT);
    }

    @Test
    void newBuildPageShowsIdentifiedCauseAsAnnotation() throws Exception {
        FreeStyleBuild build = failingBuild("Disk full", "The agent ran out of disk space");
        System.setProperty(NEW_BUILD_PAGE_DEFAULT, "true");

        HtmlPage page = page(build.getUrl());

        DomNode annotations = page.querySelector(".app-annotations");
        assertThat(annotations, notNullValue());
        String text = annotations.getTextContent();
        assertThat(text, containsString("Disk full"));
        assertThat(text, containsString("The agent ran out of disk space"));
        assertThat(text, containsString("ERROR: No space left on device"));
        assertThat(annotations.querySelector("a[href*='consoleFull#']"), notNullValue());
        assertThat(annotations.querySelector(".jenkins-\\!-danger-color"), notNullValue());
        assertThat(legacyCards(page), empty());
        assertThat(page.getWebResponse().getContentAsString(), not(containsString(CLASSIC_HEADING)));
    }

    @Test
    void classicBuildPageShowsIdentifiedProblems() throws Exception {
        FreeStyleBuild build = failingBuild("Disk full", "The agent ran out of disk space");

        String page = page(build.getUrl()).getWebResponse().getContentAsString();

        assertThat(page, containsString(CLASSIC_HEADING));
        assertThat(page, containsString("Disk full"));
        assertThat(page, not(containsString("app-annotations")));
    }

    @Test
    void newBuildPageShowsThatNoProblemWasIdentified() throws Exception {
        FreeStyleBuild build = failingBuild("Unrelated", "Does not match", ".*something else.*");
        System.setProperty(NEW_BUILD_PAGE_DEFAULT, "true");

        HtmlPage page = page(build.getUrl());

        DomNode annotations = page.querySelector(".app-annotations");
        assertThat(annotations, notNullValue());
        assertThat(annotations.getTextContent(), containsString("If you know why this problem occurred"));
        assertThat(annotations.getTextContent(), not(containsString("Unrelated")));
        assertThat(legacyCards(page), empty());
    }

    @Test
    void newJobPageLeavesIdentifiedProblemsToTheBuild() throws Exception {
        FreeStyleBuild build = failingBuild("Disk full", "The agent ran out of disk space");

        HtmlPage page = page(build.getParent().getUrl());

        assertThat(page.querySelector(".app-annotations"), nullValue());
        assertThat(legacyCards(page), empty());
        assertThat(page.getWebResponse().getContentAsString(), not(containsString("Disk full")));
    }

    @Test
    void classicJobPageShowsIdentifiedProblems() throws Exception {
        FreeStyleBuild build = failingBuild("Disk full", "The agent ran out of disk space");

        j.jenkins.setSecurityRealm(j.createDummySecurityRealm());
        User.getById(CLASSIC_USER, true)
                .addProperty(new UserExperimentalFlagsProperty(Map.of("new-job-page.flag", "false")));

        String page;
        try (JenkinsRule.WebClient wc =
                j.createWebClient().withJavaScriptEnabled(false).login(CLASSIC_USER)) {
            page = wc.goTo(build.getParent().getUrl()).getWebResponse().getContentAsString();
        }

        assertThat(page, containsString(CLASSIC_HEADING));
        assertThat(page, containsString("Disk full"));
        assertThat(page, not(containsString("app-annotations")));
    }

    @Test
    void newPagesOfSuccessfulBuildShowNoAnnotations() throws Exception {
        BuildFailureScannerHudsonTest.configureCauseAndIndication(
                "Disk full", "desc", "comment", "category", new BuildLogIndication(".*No space.*"));
        FreeStyleProject project = j.createFreeStyleProject();
        FreeStyleBuild build = j.buildAndAssertSuccess(project);
        System.setProperty(NEW_BUILD_PAGE_DEFAULT, "true");

        assertThat(page(build.getUrl()).querySelector(".app-annotations"), org.hamcrest.Matchers.nullValue());
        assertThat(page(project.getUrl()).querySelector(".app-annotations"), org.hamcrest.Matchers.nullValue());
    }

    private FreeStyleBuild failingBuild(String name, String description) throws Exception {
        return failingBuild(name, description, ".*No space left.*");
    }

    private FreeStyleBuild failingBuild(String name, String description, String pattern) throws Exception {
        BuildFailureScannerHudsonTest.configureCauseAndIndication(
                name, description, "comment", "category", new BuildLogIndication(pattern));
        FreeStyleProject project = j.createFreeStyleProject();
        project.getBuildersList().add(new PrintToLogBuilder("ERROR: No space left on device"));
        project.getBuildersList().add(new MockBuilder(Result.FAILURE));
        FreeStyleBuild build = j.assertBuildStatus(Result.FAILURE, project.scheduleBuild2(0));
        assertThat(build.getAction(FailureCauseBuildAction.class), notNullValue());
        return build;
    }

    private HtmlPage page(String url) throws Exception {
        try (JenkinsRule.WebClient wc = j.createWebClient().withJavaScriptEnabled(false)) {
            return wc.goTo(url);
        }
    }

    private static List<String> legacyCards(HtmlPage page) {
        return page.querySelectorAll(".jenkins-card").stream()
                .filter(card -> card.querySelector(".jenkins-card__title")
                        .getTextContent()
                        .strip()
                        .equals("Legacy"))
                .map(DomNode::getTextContent)
                .toList();
    }
}
