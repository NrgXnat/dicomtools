/*
 * DicomDB: org.nrg.dcm.AbstractDicomAttributeIndex
 * XNAT http://www.xnat.org
 * Copyright (c) 2017, Washington University School of Medicine
 * All Rights Reserved
 *
 * Released under the Simplified BSD.
 */
package org.nrg.dcm;

import com.google.common.base.Joiner;
import com.google.common.collect.Iterators;
import org.dcm4che3.data.ElementDictionary;
import org.dcm4che3.util.TagUtils;
import org.nrg.attr.ConversionFailureException;
import org.nrg.dicom.mizer.objects.DicomElementI;
import org.nrg.dicom.mizer.objects.DicomObjectI;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;


/**
 * @author Kevin A. Archie &lt;karchie@wustl.edu&gt;
 */
public abstract class AbstractDicomAttributeIndex implements DicomAttributeIndex {
    protected static final String[] EMPTY_STRING_ARRAY = new String[0];

    private static final int compare(final Integer[] a0, final Integer[] a1) {
        for (int i = 0; i < a0.length && i < a1.length; i++) {
            if (a0[i] != a1[i]) {
                if (null == a0[i]) {
                    return 1;
                } else if (null == a1[i]) {
                    return -1;
                } else {
                    return a0[i] - a1[i];
                }
            }
        }
        return a0.length - a1.length;
    }

    public static final String pathToString(final DicomObjectI context, final Integer[] path) {
        final StringBuilder sb = new StringBuilder();
        for (int i = 0; i < path.length - 1; i += 2) {
            sb.append(getAttributeName(context, path[i]));
            sb.append("[");
            sb.append(null == path[i + 1] ? "*" : path[i + 1]);
            sb.append("]:");
        }
        sb.append(getAttributeName(context, path[path.length - 1]));
        return sb.toString();
    }

    /* (non-Javadoc)
     * @see org.nrg.dcm.DicomAttributeIndex#compareTo(org.nrg.dcm.DicomAttributeIndex, org.dcm4che2.data.DicomObject)
     */
    public final int compareTo(final DicomAttributeIndex other, final DicomObjectI context) {
        return compare(getPath(context), other.getPath(context));
    }

    /*
     * (non-Javadoc)
     * @see org.nrg.dcm.DicomAttributeIndex#getAttributeName(org.dcm4che2.data.DicomObject)
     */

    @Override
    public String getAttributeName(DicomObjectI doi) {
        final Integer[] path = getPath(doi);
        return getAttributeName(doi, path[path.length - 1]);
    }

    public static String getAttributeName(DicomObjectI doi, int tag) {
        ElementDictionary dict = ElementDictionary.getStandardElementDictionary();
        org.dcm4che3.data.Attributes attrs = doi.getAttributes();
        String name = dict.keywordOf(tag);
        if (name != null && !name.isEmpty()) {
            return name;
        }

        if (TagUtils.isPrivateTag(tag)) {
            int creatorTag = TagUtils.creatorTagOf(tag);
            String creatorID = attrs.getString(creatorTag);
            if (creatorID != null) {
                name = ElementDictionary.keywordOf(tag, creatorID);
                if (name != null && !name.isEmpty()) {
                    return name;
                }
                return String.format("PrivateTag_%08X_%s", tag, creatorID);
            }
            return String.format("PrivateTag_%08X", tag);
        }
        return String.format("Tag_%08X", tag);
    }

    /* (non-Javadoc)
     * @see org.nrg.dcm.DicomAttributeIndex#getString(org.dcm4che2.data.DicomObject)
     */
    public final String getString(final DicomObjectI doi) throws ConversionFailureException {
        return getString(doi, null);
    }

    /*
     * (non-Javadoc)
     * @see org.nrg.dcm.DicomAttributeIndex#getString(org.dcm4che2.data.DicomObject, java.lang.String)
     */
    public final String getString(final DicomObjectI o, final String defaultValue)
            throws ConversionFailureException {
        final DicomElementI de = getElement(o);
        if (null == de) {
            return defaultValue;
        } else {
            try {
                return Joiner.on('\\').join(de.getStrings());
            } catch (UnsupportedOperationException | IllegalArgumentException e) {
                Object val = "[cannot read bytes]";
                try {
                    val = de.getBytes();
                } catch (UnsupportedOperationException ignored) {
                }
                throw new ConversionFailureException(this, val,
                        "conversion failed for " + TagUtils.toString(de.tag()) + " VR " + de.getVR(), e);
            }
        }
    }

    /* (non-Javadoc)
     * @see org.nrg.dcm.DicomAttributeIndex#getStrings(org.dcm4che2.data.DicomObject)
     */
    public final String[] getStrings(final DicomObjectI o) {
        final DicomElementI e = getElement(o);
        return null == e ? null : e.getStrings();
    }

    protected static Set<DicomElementI> getElements(
            final DicomObjectI o,
            final Integer[] path,
            final int starti,
            final Set<DicomElementI> des) {
        final int last = path.length - 1;
        if (last == starti) {
            final DicomElementI de = o.get(path[starti]);
            if (null != de) {
                des.add(de);
            }
        } else {
            DicomObjectI subo = o;
            for (int i = starti; i < last && null != subo; i += 2) {
                final DicomElementI e = subo.get(path[i]);
                if (null == e) {
                    break;
                }
                final Integer subi = path[i + 1];
                if (null == subi) {
                    final int substarti = i + 2;
                    for (int ei = 0; ei < e.countItems(); ei++) {
                        getElements(e.getDicomObject(ei), path, substarti, des);
                    }
                    break;
                } else {
                    subo = e.getDicomObject(subi);
                }
            }
        }
        return des;
    }

    protected static final DicomElementI getElement(final DicomObjectI doi, final Integer[] path) {
        final Set<DicomElementI> es = getElements(doi, path, 0, new LinkedHashSet<>());
        final Iterator<DicomElementI> esi = es.iterator();
        if (!esi.hasNext()) {
            return null;
        }
        final DicomElementI e0 = esi.next();
        if (esi.hasNext()) {
            return new MultipleDicomElement(doi, e0, Iterators.toArray(esi, DicomElementI.class));
        } else {
            return e0;
        }
    }
}
