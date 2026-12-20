package fm;

import java.time.LocalDateTime;
import static fm.Rules.*;

/** 全院使用统一半小时网格，起始时刻相同即代表时段冲突。 */
final class Visit {
    static final int DURATION_MINUTES=30;
    private static final int NOTICE_MINUTES=30;
    private final LocalDateTime start;

    Visit(String value) {
        start=LocalDateTime.parse(value,TIME);
        check(value.length()==16,"时间格式错误");
    }

    String futureTime() {
        check(start.getMinute()%DURATION_MINUTES==0,"请选择整点或半点");
        check(start.isAfter(LocalDateTime.now()),"请选择未来的时段");
        return start.format(TIME);
    }

    void requireCancelable() {
        check(!start.minusMinutes(NOTICE_MINUTES).isBefore(LocalDateTime.now()),
              "距开诊不足 "+NOTICE_MINUTES+" 分钟，无法取消");
    }
}

