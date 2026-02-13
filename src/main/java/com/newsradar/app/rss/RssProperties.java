package com.newsradar.app.rss;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "rss")
public class RssProperties {
    private List<RssSourceDefinition> sources = new ArrayList<>();
    private List<String> sourceFiles = new ArrayList<>();
    private Filter filter = new Filter();

    public List<RssSourceDefinition> getSources() {
        return sources;
    }

    public void setSources(List<RssSourceDefinition> sources) {
        this.sources = sources;
    }

    public List<String> getSourceFiles() {
        return sourceFiles;
    }

    public void setSourceFiles(List<String> sourceFiles) {
        this.sourceFiles = sourceFiles;
    }

    public Filter getFilter() {
        return filter;
    }

    public void setFilter(Filter filter) {
        this.filter = filter;
    }

    public static class Filter {
        private List<String> whitelist = new ArrayList<>();
        private List<String> blacklist = new ArrayList<>();

        public List<String> getWhitelist() {
            return whitelist;
        }

        public void setWhitelist(List<String> whitelist) {
            this.whitelist = whitelist;
        }

        public List<String> getBlacklist() {
            return blacklist;
        }

        public void setBlacklist(List<String> blacklist) {
            this.blacklist = blacklist;
        }
    }
}
