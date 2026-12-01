package nextstep.member.domain;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import nextstep.common.domain.BusinessRuleException;

import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    private static final int POINT_USAGE_UNIT = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    @Enumerated(EnumType.STRING)
    private Grade grade;

    private String cardNo;

    private String email;

    private int points;

    public Member(String name, Grade grade, String cardNo, String email) {
        this.name = name;
        this.grade = grade;
        this.cardNo = cardNo;
        this.email = email;
    }

    public static Member join(String name) {
        return new Member(name, Grade.NORMAL, null, null);
    }

    public void changeGrade(Grade grade) {
        this.grade = grade;
    }

    public void earnPoints(int eligibleAmount) {
        points = Math.addExact(points, grade.calculateEarnedPoints(eligibleAmount));
    }

    public int calculateUsablePoints(int pointsToUse, int pointLimit) {
        validatePointsToUse(pointsToUse);
        int usablePoints = Math.min(pointsToUse, pointLimit);
        return usablePoints / POINT_USAGE_UNIT * POINT_USAGE_UNIT;
    }

    public void usePoints(int pointsToUse) {
        validatePointsToUse(pointsToUse);
        points -= pointsToUse;
    }

    private void validatePointsToUse(int pointsToUse) {
        if (pointsToUse < 0 || pointsToUse % POINT_USAGE_UNIT != 0) {
            throw new BusinessRuleException("사용 포인트는 0 이상이며 100포인트 단위여야 합니다.");
        }
        if (pointsToUse > points) {
            throw new BusinessRuleException("보유 포인트보다 많이 사용할 수 없습니다.");
        }
    }
}
