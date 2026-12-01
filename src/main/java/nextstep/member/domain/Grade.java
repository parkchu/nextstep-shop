package nextstep.member.domain;

/** 회원 등급. */
public enum Grade {
    NORMAL(1),
    SILVER(0),
    GOLD(2),
    VIP(3);

    private final int pointRatePercent;

    Grade(int pointRatePercent) {
        this.pointRatePercent = pointRatePercent;
    }

    int calculateEarnedPoints(int eligibleAmount) {
        return (int) ((long) eligibleAmount * pointRatePercent / 100);
    }
}
