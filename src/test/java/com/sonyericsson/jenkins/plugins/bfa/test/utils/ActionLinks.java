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
import java.net.URISyntaxException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import net.sf.json.JSONArray;
import net.sf.json.JSONException;
import net.sf.json.JSONObject;
import org.htmlunit.html.DomElement;
import org.htmlunit.html.DomNode;
import org.htmlunit.html.HtmlAnchor;
import org.htmlunit.html.HtmlPage;
import org.htmlunit.html.HtmlTemplate;

/**
 * Finds action links on a page, regardless of whether the actions are rendered as side panel
 * anchors (classic layout) or in the app bar overflow menu (new job page layout), where the primary
 * actions are embedded as JSON in a template and the remaining ones are loaded from {@code contextMenu}.
 */
public final class ActionLinks {

    private ActionLinks() {
    }

    /**
     * Collects the hrefs of all action links on the page.
     *
     * @param page the page
     * @return the hrefs, as rendered for anchors and resolved against the menu base url for overflow menu items
     * @throws IOException if the overflow menu items could not be loaded
     */
    public static List<String> getActionHrefs(HtmlPage page) throws IOException {
        List<String> hrefs = new ArrayList<>();
        for (HtmlAnchor anchor : page.getAnchors()) {
            hrefs.add(anchor.getHrefAttribute());
        }
        for (DomElement element : page.getElementsByTagName("template")) {
            String content = ((HtmlTemplate)element).getContent().getTextContent();
            if (content == null || !content.trim().startsWith("{")) {
                continue;
            }
            try {
                JSONObject menu = JSONObject.fromObject(content.trim());
                collectMenuHrefs(menu, stringOf(menu, "url"), hrefs);
            } catch (JSONException e) {
                // not an actions menu
            }
        }
        for (DomNode node : page.querySelectorAll("[data-jumplist-type='menu'][data-href]")) {
            String baseUrl = ((DomElement)node).getAttribute("data-href");
            URL menuUrl;
            try {
                menuUrl = page.getUrl().toURI().resolve(baseUrl + "contextMenu?menu-only=true").toURL();
            } catch (URISyntaxException e) {
                throw new IOException(e);
            }
            String json = page.getWebClient().getPage(menuUrl).getWebResponse().getContentAsString();
            collectMenuHrefs(JSONObject.fromObject(json), baseUrl, hrefs);
        }
        return hrefs;
    }

    /**
     * Checks whether the page contains an action link whose href ends with the provided suffix.
     *
     * @param page   the page
     * @param suffix the suffix
     * @return true if so
     * @throws IOException if the overflow menu items could not be loaded
     */
    public static boolean hasActionLinkEndingWith(HtmlPage page, String suffix) throws IOException {
        return getActionHrefs(page).stream().anyMatch(href -> href.endsWith(suffix));
    }

    private static void collectMenuHrefs(JSONObject menu, String baseUrl, List<String> hrefs) {
        JSONArray items = menu.optJSONArray("items");
        if (items == null) {
            return;
        }
        for (Object o : items) {
            if (!(o instanceof JSONObject)) {
                continue;
            }
            JSONObject item = (JSONObject)o;
            String url = stringOf(item, "url");
            JSONObject event = item.optJSONObject("event");
            if (url.isEmpty() && event != null) {
                url = stringOf(event, "url");
            }
            if (!url.isEmpty()) {
                if (!url.startsWith("/") && !url.contains("://")) {
                    url = baseUrl + url;
                }
                hrefs.add(url);
            }
            JSONObject subMenu = item.optJSONObject("subMenu");
            if (subMenu != null) {
                collectMenuHrefs(subMenu, baseUrl, hrefs);
            }
        }
    }

    private static String stringOf(JSONObject object, String key) {
        Object value = object.opt(key);
        if (value instanceof String) {
            return (String)value;
        }
        return "";
    }
}
