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

package com.sonyericsson.jenkins.plugins.bfa.test.utils;

import java.io.IOException;
import org.htmlunit.html.HtmlElement;
import org.htmlunit.html.HtmlPage;

/**
 * Helpers for the app bar shown on the new job page.
 */
public final class AppBar {

    private static final int MENU_LOAD_TIMEOUT_MS = 5000;

    private AppBar() {
    }

    /**
     * Opens the app bar overflow menu, if the page has one, so that its actions are rendered as anchors.
     *
     * @param page the page
     * @throws IOException if the menu could not be opened
     */
    public static void openOverflowMenu(HtmlPage page) throws IOException {
        HtmlElement button = page.querySelector("[data-testid='app-bar-overflow-button']");
        // TODO can be removed after baseline is above https://github.com/jenkinsci/jenkins/pull/27447
        if (button == null) {
            return;
        }
        button.focus();
        button.click();
        page.getWebClient().waitForBackgroundJavaScript(MENU_LOAD_TIMEOUT_MS);
    }
}
