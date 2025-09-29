/*
 * DicomDB: org.nrg.dcm.ChainedDicomAttributeIndex
 * XNAT http://www.xnat.org
 * Copyright (c) 2017, Washington University School of Medicine
 * All Rights Reserved
 *
 * Released under the Simplified BSD.
 */
package org.nrg.dcm;

import com.google.common.collect.Lists;
import org.dcm4che3.data.Attributes;
import org.nrg.dicomtools.utilities.DicomUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.stream.Stream;

/**
 * Attribute index that takes a list of tag paths, and returns the value(s) from the first of those paths
 * that can be evaluated. Generally used for a "is this attribute present? no, then try this one"
 * chain of possibilities.
 */
public final class ChainedDicomAttributeIndex extends AbstractDicomAttributeIndex
        implements DicomAttributeIndex {
    private static final Integer[] NO_PATH = {};
    private final        Logger    logger  = LoggerFactory.getLogger(ChainedDicomAttributeIndex.class);
    private final String          id;
    private final List<Integer[]> paths;

    public ChainedDicomAttributeIndex(final String id, final Iterable<Integer[]> paths) {
        this.id = id;
        this.paths = Lists.newArrayList(paths);
    }

    public ChainedDicomAttributeIndex(final String id, final Integer[]... paths) {
        this(id, Arrays.asList(paths));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getAttributeName(final Attributes attributes) {
        return id;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getColumnName() {
        return id;
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public Integer[] getPath(final Attributes context) {
        return paths.stream()
                .filter(path -> !getNestedContexts(context, path).isEmpty())
                .findFirst()
                .orElse(NO_PATH);
    }

    private Stream<String[]> getAllValues(final Attributes o){
        return paths.stream()
                .map(path -> {
                    final int lastTag = path[path.length - 1];
                    return getNestedContexts(o, path).stream()
                            .map(context -> context.getStrings(lastTag))
                            .map(DicomUtils::combineValues) // join values at each context
                            .toArray(String[]::new); // build array of values from each context
                })
                .filter(vals -> vals.length > 0);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getString(final Attributes o) {
        return getString(o, null);

    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getString(final Attributes o, final String defaultValue) {
        return getAllValues(o).map(DicomUtils::combineValues).findFirst().orElse(defaultValue);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String[] getStrings(final Attributes o) {
        return getAllValues(o).findFirst().orElseGet(() -> new String[]{});
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        final Attributes o = new Attributes();
        return paths.stream().reduce(new StringJoiner(",", "Chained[", "]"),
                        (j, p) -> j.add(pathToString(o, p)),
                        StringJoiner::merge)
                .toString();
    }
}
