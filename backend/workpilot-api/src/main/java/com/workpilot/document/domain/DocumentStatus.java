package com.workpilot.document.domain;

/**
 * Processing lifecycle states for an uploaded WorkPilot document.
 */
public enum DocumentStatus {
    UPLOADED,
    PROCESSING,
    INDEXED,
    FAILED
}
