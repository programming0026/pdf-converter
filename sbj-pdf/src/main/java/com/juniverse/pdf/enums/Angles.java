package com.juniverse.pdf.enums;

import lombok.Getter;

/**
 *
 * @author Java Universe
 */
@Getter
public enum Angles {
    /** Rotation of 45 degrees. */
    DEGREE_45(45),
    /** Rotation of 90 degrees. */
    DEGREE_90(90),
    /** Rotation of 180 degrees. */
    DEGREE_180(180),
    /** Rotation of 270 degrees. */
    DEGREE_270(270),
    /** Rotation of 360 degrees. */
    DEGREE_360(360);

    Angles(Integer degree) {
        this.degree = degree;
    }

    /** The rotation in degrees. */
    private final Integer degree;
}
