package com.newsradar.app.rss;

public class RssError {
    private String source;
    private String message;

    public RssError() {
    }

    public RssError(String source, String message) {
        this.source = source;
        this.message = message;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
