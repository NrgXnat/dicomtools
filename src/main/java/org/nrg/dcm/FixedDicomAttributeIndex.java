/*
 * DicomDB: org.nrg.dcm.FixedDicomAttributeIndex
 * XNAT http://www.xnat.org
 * Copyright (c) 2017, Washington University School of Medicine
 * All Rights Reserved
 *
 * Released under the Simplified BSD.
 */
package org.nrg.dcm;

import org.dcm4che3.data.Attributes;
import org.dcm4che3.data.ItemPointer;
import org.dcm4che3.util.TagUtils;
import org.nrg.attr.ConversionFailureException;
import org.nrg.dicomtools.utilities.DicomUtils;

import java.util.Arrays;
import java.util.StringJoiner;

public final class FixedDicomAttributeIndex extends AbstractDicomAttributeIndex implements DicomAttributeIndex {
    private final int[] path;
    private final ItemPointer[] itemPointer;
    private final int lastTag;
    private final String column;

    public FixedDicomAttributeIndex(final String columnName, final int... tagPath) {
        if (0 == tagPath.length) {
            throw new IllegalArgumentException("must provide at least one tag");
        } else if (tagPath.length % 2 != 1) {
            throw new IllegalArgumentException("tag path must have odd number of components");
        }
        path = new int[tagPath.length];
        System.arraycopy(tagPath, 0, path, 0, tagPath.length);

        itemPointer = new ItemPointer[tagPath.length/2];
        for (int i = 0; i < tagPath.length-1; i += 2) {
            itemPointer[i/2] = new ItemPointer(tagPath[i], tagPath[i+1]);
        }
        lastTag = tagPath[tagPath.length-1];

        column = columnName;
    }

    public FixedDicomAttributeIndex(final int... tagPath) {
        this(makeColumnName(tagPath), tagPath);
    }

    private static String makeColumnName(final int[] tagPath) {
        final StringBuilder sb = new StringBuilder("ft");
        sb.append(String.format("%1$08x", tagPath[0]));
        for (int i = 1; i < tagPath.length; i++) {
            sb.append("_").append(String.format("%1$08x", tagPath[i]));
        }
        return sb.toString();
    }

    /* (non-Javadoc)
     * @see org.nrg.dcm.DicomAttributeIndex#getColumnName()
     */
    public String getColumnName() {
        return column;
    }

    private Integer[] getPath() {
        final Integer[] path = new Integer[this.path.length];
        for (int i = 0; i < path.length; i++) {
            path[i] = this.path[i];
        }
        return path;
    }

    public Integer[] getPath(final Attributes context) {
        return getPath();
    }

    private Attributes getContainingDataset(final Attributes dataset) {
        return itemPointer.length > 0 ? dataset.getNestedDataset(itemPointer) : dataset;
    }

    @Override
    public String getString(final Attributes o) throws ConversionFailureException {
        return DicomUtils.combineValues(getContainingDataset(o).getStrings(lastTag));
    }

    @Override
    public String getString(Attributes o, String defaultValue) throws ConversionFailureException {
        final String[] values = getContainingDataset(o).getStrings(lastTag);
        return null == values || 0 == values.length ? defaultValue : DicomUtils.combineValues(values);
    }

    @Override
    public String[] getStrings(final Attributes o) {
       return getContainingDataset(o).getStrings(lastTag);
    }

    /*
     * (non-Javadoc)
     * @see java.lang.Object#toString()
     */
    @Override
    public String toString() {
        return Arrays.stream(path).mapToObj(TagUtils::toString)
                .reduce(new StringJoiner(":", "Fixed[", "]"), StringJoiner::add, StringJoiner::merge)
                .toString();
    }

    /*
     * (non-Javadoc)
     * @see java.lang.Object#hashCode()
     */
    @Override
    public int hashCode() {
        return Arrays.hashCode(path);
    }

    /*
     * (non-Javadoc)
     * @see java.lang.Object#equals(java.lang.Object)
     */
    @Override
    public boolean equals(final Object o) {
        return o instanceof FixedDicomAttributeIndex &&
                Arrays.equals(path, ((FixedDicomAttributeIndex) o).path);
    }


    @Deprecated
    public static DicomAttributeIndex[] makeIndices(int... tags) {
        final DicomAttributeIndex[] indices = new DicomAttributeIndex[tags.length];
        for (int i = 0; i < tags.length; i++) {
            indices[i] = new FixedDicomAttributeIndex(tags[i]);
        }
        return indices;
    }

    @Deprecated
    public static DicomAttributeIndex[] makeIndices(Integer... tags) {
        final DicomAttributeIndex[] indices = new DicomAttributeIndex[tags.length];
        for (int i = 0; i < tags.length; i++) {
            indices[i] = new FixedDicomAttributeIndex(tags[i]);
        }
        return indices;
    }
}
