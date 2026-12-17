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
import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.model.Actionable;
import jenkins.management.Badge;
import jenkins.model.annotations.Annotation;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;

/**
 * Tells users of the new job and build pages that no known problem was identified in a failed build.
 *
 * @see PluginImpl#isNoCausesEnabled()
 */
@Restricted(NoExternalUse.class)
public class NoFailureCauseAnnotation extends Annotation {

    /**
     * Constructor.
     *
     * @param object the job or build the annotation is shown on.
     */
    NoFailureCauseAnnotation(@NonNull Actionable object) {
        super(object);
    }

    /**
     * The configured message, formatted by the markup formatter.
     *
     * @return HTML, or null when there is no message.
     */
    @CheckForNull
    public String getMessageHtml() {
        return FailureCauseAnnotation.translate(PluginImpl.getInstance().getNoCausesMessage());
    }

    @NonNull
    @Override
    public String getDisplayName() {
        return Messages.NoFailureCauseAnnotation_DisplayName();
    }

    @NonNull
    @Override
    public Badge.Severity getSeverity() {
        return Badge.Severity.INFO;
    }
}
