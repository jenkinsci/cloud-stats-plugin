/*
 * The MIT License
 *
 * Copyright (c) Red Hat, Inc.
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
package org.jenkinsci.plugins.cloudstats;

import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;

/** A row of a list of clouds or templates: its name, its health and the page it opens. */
@Restricted(NoExternalUse.class) // view only
public final class HealthRow {

    /** The name of the attempts that have no template, among those of templates. */
    /*package*/ static final String NO_TEMPLATE = "No template";

    private final @CheckForNull String name;
    private final @NonNull Health health;
    private final @CheckForNull String href;
    private final boolean selected;

    /**
     * @param name The cloud or template.
     * @param href The page the row opens, or null when there is none.
     * @param selected Whether it is the template whose statistics the page shows.
     */
    public HealthRow(@CheckForNull String name, @NonNull Health health, @CheckForNull String href, boolean selected) {
        this.name = name;
        this.health = health;
        this.href = href;
        this.selected = selected;
    }

    public @CheckForNull String getName() {
        return name;
    }

    public @NonNull Health getHealth() {
        return health;
    }

    public @CheckForNull String getHref() {
        return href;
    }

    public boolean isSelected() {
        return selected;
    }

    /** The query that shows only the template's statistics. */
    /*package*/ static @NonNull String templateQuery(@NonNull String template) {
        return "template=" + URLEncoder.encode(template, StandardCharsets.UTF_8);
    }
}
