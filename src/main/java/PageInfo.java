package comp4321;

import java.io.Serializable;

public class PageInfo implements Serializable {
    private static final long serialVersionUID = 1L;

    public String title;
    public String url;
    public long lastModified;
    public long size;

    public PageInfo(String title, String url, long lastModified, long size) {
        this.title = title;
        this.url = url;
        this.lastModified = lastModified;
        this.size = size;
    }
}