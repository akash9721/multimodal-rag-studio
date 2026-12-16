package com.mmda.MultiModalApplication.dto;

/**
 * One retrieved passage, shown under the answer in the GUI.
 *
 * @param number  1-based number used in the prompt and in the answer's citations, e.g. [2]
 * @param file    document the passage comes from
 * @param chunk   position of the passage inside that document (1-based)
 * @param total   how many chunks the document has
 * @param excerpt the first part of the passage text (for the "show passage" view)
 */
public record SourceInfo(int number, String file, int chunk, int total, String excerpt) {
}
