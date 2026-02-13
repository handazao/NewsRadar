package com.newsradar.app.rss;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import com.newsradar.app.dedup.DedupProperties;
import com.newsradar.app.dedup.DedupService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

@Service
public class RssService {
    private static final Logger log = LoggerFactory.getLogger(RssService.class);

    private final RssSourceRegistry sourceRegistry;
    private final HttpClient httpClient;
    private final DedupService dedupService;
    private final DedupProperties dedupProperties;

    public RssService(
            RssSourceRegistry sourceRegistry,
            DedupService dedupService,
            DedupProperties dedupProperties) {
        this.sourceRegistry = sourceRegistry;
        this.dedupService = dedupService;
        this.dedupProperties = dedupProperties;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public RssFetchResponse fetchAll() {
        return fetchFromSources(sourceRegistry.listEnabledUrls(), true);
    }

    public RssFetchResponse fetchAll(boolean deduplicate) {
        return fetchFromSources(sourceRegistry.listEnabledUrls(), deduplicate);
    }

    public RssFetchResponse fetchFromSources(List<String> sources) {
        return fetchFromSources(sources, true);
    }

    public RssFetchResponse fetchFromSources(List<String> sources, boolean deduplicate) {
        List<String> safeSources = sources == null ? List.of() : sources;
        RssFetchResponse response = new RssFetchResponse();
        List<RssItem> items = new ArrayList<>();
        List<RssError> errors = new ArrayList<>();

        for (String source : safeSources) {
            if (source == null || source.isBlank()) {
                continue;
            }
            try {
                List<RssItem> fetched = fetchSingleSource(source);
                log.info("RSS fetched {} items from {}", fetched.size(), source);
                items.addAll(fetched);
            } catch (Exception ex) {
                errors.add(new RssError(source, ex.getMessage()));
                log.warn("RSS fetch failed from {}: {}", source, ex.getMessage());
            }
        }

        boolean doDedup = deduplicate && (dedupProperties == null || dedupProperties.isEnabled());
        List<RssItem> finalItems;
        if (doDedup) {
            long start = System.currentTimeMillis();
            log.info("RSS dedup starting for {} items.", items.size());
            finalItems = deduplicate(items);
            long elapsed = System.currentTimeMillis() - start;
            log.info("RSS dedup completed in {} ms.", elapsed);
        } else {
            finalItems = items;
            log.info("RSS dedup disabled; returning {} items.", items.size());
        }
        if (!items.isEmpty()) {
            log.info("RSS aggregated {} items, deduped to {}", items.size(), finalItems.size());
        } else {
            log.info("RSS aggregated 0 items from all sources.");
        }
        response.setItems(finalItems);
        response.setErrors(errors);
        response.setCount(finalItems.size());
        return response;
    }

    private List<RssItem> fetchSingleSource(String source) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(source))
                .timeout(Duration.ofSeconds(15))
                .header("User-Agent", "NewsRadar/0.1")
                .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml")
                .GET()
                .build();

        HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("HTTP " + response.statusCode());
        }

        byte[] body = response.body();
        if (body == null || body.length == 0) {
            return List.of();
        }

        Document document = parseXml(body);
        Element root = document.getDocumentElement();
        String rootName = normalizeName(root);

        if ("rss".equals(rootName)) {
            return parseRss(root, source);
        }
        if ("feed".equals(rootName)) {
            return parseAtom(root, source);
        }

        if (hasElements(root, "item")) {
            return parseRss(root, source);
        }
        if (hasElements(root, "entry")) {
            return parseAtom(root, source);
        }

        throw new IllegalStateException("Unsupported feed format: " + rootName);
    }

    private Document parseXml(byte[] body) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        try {
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        } catch (Exception ignored) {
            // Best-effort to block DOCTYPE on all parsers.
        }
        factory.setNamespaceAware(true);
        factory.setExpandEntityReferences(false);
        factory.setXIncludeAware(false);
        DocumentBuilder builder = factory.newDocumentBuilder();
        return builder.parse(new ByteArrayInputStream(body));
    }

    private List<RssItem> parseRss(Element root, String source) {
        Element channel = firstChildElement(root, "channel");
        String feedTitle = channel == null ? null : textOf(channel, "title");
        List<RssItem> items = new ArrayList<>();

        NodeList nodeList = channel == null ? elementsByTagName(root, "item") : elementsByTagName(channel, "item");
        if (channel != null && nodeList.getLength() == 0) {
            nodeList = elementsByTagName(root, "item");
        }
        for (int i = 0; i < nodeList.getLength(); i++) {
            Node node = nodeList.item(i);
            if (node.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element item = (Element) node;
            RssItem rssItem = new RssItem();
            rssItem.setSource(source);
            rssItem.setFeedTitle(feedTitle);
            rssItem.setTitle(textOf(item, "title"));
            rssItem.setLink(textOf(item, "link"));
            rssItem.setSummary(textOf(item, "description"));
            rssItem.setPublishedAt(textOf(item, "pubDate"));
            rssItem.setId(textOf(item, "guid"));
            items.add(rssItem);
        }

        return items;
    }

    private List<RssItem> parseAtom(Element root, String source) {
        String feedTitle = textOf(root, "title");
        List<RssItem> items = new ArrayList<>();

        NodeList nodeList = elementsByTagName(root, "entry");
        for (int i = 0; i < nodeList.getLength(); i++) {
            Node node = nodeList.item(i);
            if (node.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element entry = (Element) node;
            RssItem rssItem = new RssItem();
            rssItem.setSource(source);
            rssItem.setFeedTitle(feedTitle);
            rssItem.setTitle(textOf(entry, "title"));
            rssItem.setLink(atomLink(entry));
            rssItem.setSummary(firstNonBlank(textOf(entry, "summary"), textOf(entry, "content")));
            rssItem.setPublishedAt(firstNonBlank(textOf(entry, "updated"), textOf(entry, "published")));
            rssItem.setId(textOf(entry, "id"));
            items.add(rssItem);
        }

        return items;
    }

    private List<RssItem> deduplicate(List<RssItem> items) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        List<RssItem> results = new ArrayList<>(items.size());
        for (RssItem item : items) {
            if (item == null) {
                continue;
            }
            String link = item.getLink();
            if (link == null || link.isBlank()) {
                results.add(item);
                continue;
            }
            if (dedupService.markIfNew(link)) {
                results.add(item);
            }
        }
        return results;
    }

    private String atomLink(Element entry) {
        NodeList links = elementsByTagName(entry, "link");
        String fallback = null;
        for (int i = 0; i < links.getLength(); i++) {
            Node node = links.item(i);
            if (node.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element link = (Element) node;
            String href = link.getAttribute("href");
            if (fallback == null || fallback.isBlank()) {
                fallback = href;
            }
            String rel = link.getAttribute("rel");
            if ("alternate".equalsIgnoreCase(rel) && href != null && !href.isBlank()) {
                return href;
            }
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback;
        }
        return null;
    }

    private String textOf(Element parent, String tagName) {
        Element child = firstChildElement(parent, tagName);
        if (child == null) {
            return null;
        }
        String text = child.getTextContent();
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isBlank() ? null : trimmed;
    }

    private Element firstChildElement(Element parent, String tagName) {
        NodeList nodeList = parent.getChildNodes();
        for (int i = 0; i < nodeList.getLength(); i++) {
            Node node = nodeList.item(i);
            if (node.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            String nodeName = node.getNodeName();
            String localName = node.getLocalName();
            if (tagName.equals(nodeName) || tagName.equals(localName)) {
                return (Element) node;
            }
        }
        return null;
    }

    private NodeList elementsByTagName(Element element, String tagName) {
        try {
            return element.getElementsByTagNameNS("*", tagName);
        } catch (Exception ignored) {
            return element.getElementsByTagName(tagName);
        }
    }

    private boolean hasElements(Element element, String tagName) {
        return elementsByTagName(element, tagName).getLength() > 0;
    }

    private String normalizeName(Element element) {
        String name = element.getLocalName();
        if (name == null || name.isBlank()) {
            name = element.getNodeName();
        }
        if (name == null) {
            return "";
        }
        String trimmed = name.trim();
        int colonIndex = trimmed.indexOf(':');
        if (colonIndex >= 0 && colonIndex + 1 < trimmed.length()) {
            trimmed = trimmed.substring(colonIndex + 1);
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    private String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        if (second != null && !second.isBlank()) {
            return second;
        }
        return null;
    }
}
