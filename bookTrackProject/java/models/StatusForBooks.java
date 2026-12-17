package com.dmytro.booktrack;

public enum StatusForBooks {
    PLANNED(0),
    READING(1),
    FINISHED(2);

    private final int code;
    StatusForBooks(int code) {
        this.code = code;
    }
    public int getCode() {
        return code;
    }
    public static StatusForBooks fromCode(int code) {
        for (StatusForBooks status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown status code: " + code);
    }
}
