package com.itguangtou;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;

class PersistenceBoundaryTests {
    private static final Pattern DIRECT_SQL = Pattern.compile(
            "(?i)\\b(?:JdbcTemplate|NamedParameterJdbcTemplate|JdbcClient|java\\.sql|org\\.springframework\\.jdbc)\\b"
            + "|\\.setSql\\s*\\(|@(?:Select|Insert|Update|Delete)\\s*\\("
            + "|[\"]+\\s*(?:select\\s+.+?\\s+from|insert\\s+into|update\\s+\\w+\\s+set|delete\\s+from)\\b");

    @Test
    void keepDatabaseAccessBehindMappers() throws IOException {
        Path root = Path.of("src/main/java/com/itguangtou");
        for (String layer : new String[]{"controller", "service"}) {
            try (var files = Files.walk(root.resolve(layer))) {
                for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                    String source = Files.readString(file);
                    assertFalse(DIRECT_SQL.matcher(source).find(), file + " 请使用 MP 或 Mapper 方法");
                    if (layer.equals("controller")) {
                        assertFalse(source.contains("com.itguangtou.mapper.")
                                || source.contains("com.baomidou.mybatisplus.core.toolkit.Wrappers"),
                                file + " 请通过 Service 访问数据");
                    }
                }
            }
        }
    }
}
