package com.newsradar.app.rss;

import java.util.ArrayList;
import java.util.List;

public class RssFetchResponse {
    private List<RssItem> items = new ArrayList<>();
    private List<RssError> errors = new ArrayList<>();
    private int count;

    public List<RssItem> getItems() {
        return items;
    }

    public void setItems(List<RssItem> items) {
        this.items = items;
    }

    public List<RssError> getErrors() {
        return errors;
    }

    public void setErrors(List<RssError> errors) {
        this.errors = errors;
    }

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
    }
}
