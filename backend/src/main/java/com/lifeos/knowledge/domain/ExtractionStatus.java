package com.lifeos.knowledge.domain;

/**
 * Explicit text-extraction outcome so partial or unsupported files are never misrepresented as indexed.
 */
public enum ExtractionStatus {
    NOT_APPLICABLE,
    EXTRACTED,
    PARTIAL,
    FAILED,
    UNSUPPORTED
}
