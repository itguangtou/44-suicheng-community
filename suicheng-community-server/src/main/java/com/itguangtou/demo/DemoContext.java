package com.itguangtou.demo;

/** 只有已校验的演示会话和隔离任务可以选择业务库。 */
public final class DemoContext {
    private static final ThreadLocal<String> SCOPE = new ThreadLocal<>();
    private DemoContext() {}
    public static String catalog() { return SCOPE.get(); }
    static void enter(String catalog) {
        if (!catalog.matches("sc_demo_b[0-9a-f]{32}") || SCOPE.get()!=null)
            throw new IllegalStateException("演示库无效");
        SCOPE.set(catalog);
    }
    static void leave() { SCOPE.remove(); }
    public record Identity(long id, String type) {}
}
