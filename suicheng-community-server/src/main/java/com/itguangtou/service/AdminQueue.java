package com.itguangtou.service;

import com.itguangtou.pojo.entity.ShopApplication;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.function.Function;
import java.util.function.ToIntFunction;

final class AdminQueue {
    private AdminQueue() {}

    // 同一待办级别先进先出，已处理共用一个倒序队列。缺失时间放在同组末尾。
    static <T, K extends Comparable<? super K>, I extends Comparable<? super I>> Comparator<T> order(
            ToIntFunction<T> priority, int history, Function<T,K> time, Function<T,I> id) {
        Comparator<T> waiting = Comparator.comparing(time, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(id);
        Comparator<T> done = Comparator.comparing(time, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(id, Comparator.reverseOrder());
        return Comparator.comparingInt(priority).thenComparing((a,b) ->
                (priority.applyAsInt(a) == history ? done : waiting).compare(a,b));
    }

    static Comparator<ShopApplication> applications() {
        return order(s -> "pending".equals(s.getStatus()) ? 0 : 1, 1,
                s -> "pending".equals(s.getStatus()) || s.getReviewedAt()==null ? s.getSubmittedAt() : s.getReviewedAt(),
                ShopApplication::getId);
    }
}
