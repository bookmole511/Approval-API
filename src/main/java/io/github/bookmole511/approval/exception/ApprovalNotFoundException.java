package io.github.bookmole511.approval.exception;

public class ApprovalNotFoundException extends RuntimeException {
    public ApprovalNotFoundException() {
        super("승인 요청을 찾을 수 없습니다.");
    }
}
