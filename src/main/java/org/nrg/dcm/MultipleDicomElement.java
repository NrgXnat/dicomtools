package org.nrg.dcm;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Iterables;
import com.google.common.collect.Sets;
import org.dcm4che3.data.Tag;
import org.dcm4che3.data.VR;
import org.dcm4che3.util.TagUtils;
import org.nrg.dicom.mizer.objects.AbstractDicomElement;
import org.nrg.dicom.mizer.objects.DicomElementI;
import org.nrg.dicom.mizer.objects.DicomObjectI;
import org.nrg.util.ByteArray;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;

public class MultipleDicomElement extends AbstractDicomElement implements DicomElementI {
    private final Logger logger = LoggerFactory.getLogger(MultipleDicomElement.class);
    public static final Set<Integer> unmergeable = ImmutableSet.of(Tag.ImageOrientationPatient,
            Tag.PixelSpacing);	// TODO: find more. they're out there.

    public static final Set<VR> unmergeable_VRs = ImmutableSet.of(VR.AE, VR.AS, VR.AT, VR.DA,
            VR.DT, VR.OB, VR.OF, VR.OW, VR.PN, VR.SQ, VR.TM, VR.UN, VR.UT);

    public static final byte[] STRING_DELIM = "\\".getBytes();
    public static final byte[] BINARY_DELIM = new byte[0];

    public static final Map<VR,byte[]> separators = new ImmutableMap.Builder<VR,byte[]>()
            .put(VR.CS, STRING_DELIM)
            .put(VR.DS, STRING_DELIM)
            .put(VR.FL, BINARY_DELIM)
            .put(VR.FD, BINARY_DELIM)
            .put(VR.IS, STRING_DELIM)
            .put(VR.LO, STRING_DELIM)
            .put(VR.LT, STRING_DELIM)
            .put(VR.SH, STRING_DELIM)
            .put(VR.SL, BINARY_DELIM)
            .put(VR.SS, BINARY_DELIM)
            .put(VR.ST, STRING_DELIM)
            .put(VR.UI, STRING_DELIM)
            .put(VR.UL, BINARY_DELIM)
            .put(VR.US, BINARY_DELIM)
            .build();

    public static final Map<VR,Integer> binarySizes = new ImmutableMap.Builder<VR,Integer>()
            .put(VR.FL, 4)
            .put(VR.FD, 8)
            .put(VR.SL, 4)
            .put(VR.SS, 2)
            .put(VR.UL, 4)
            .put(VR.US, 2)
            .build();


    private final int tag;
    private final VR vr;
    private final Set<byte[]> unmerged = Sets.newLinkedHashSet();
    private byte[] bytes;

    public MultipleDicomElement(final DicomObjectI doi, final DicomElementI primaryElement, final DicomElementI...elements) {
        super(doi.getAttributes(), primaryElement.tag());
        check(primaryElement);
        this.tag = primaryElement.tag();
        this.vr = primaryElement.getVR();
        this.bytes = doi.getBytes(tag);
        add(elements);
    }

    private static DicomElementI check(final DicomElementI e) {
        if (e.hasItems()) {
            throw new IllegalArgumentException("cannot merge compound DicomElement");
        }
        return e;
    }

    public synchronized DicomElementI add(final DicomElementI element) {
        check(element);
        if (tag != element.tag()) {
            throw new IllegalArgumentException("can't merge DicomElements with different tags");
        }
        if (!this.vr.equals(element.getVR())) {
            throw new IllegalArgumentException("can't merge DicomElements with different VRs");
        }
        final byte[] newBytes = element.getBytes();
        synchronized (this) {
            if (!Arrays.equals(bytes, newBytes)) {
                if (unmergeable.contains(tag) || unmergeable_VRs.contains(element.getVR())) {
                    if (null != this.bytes) {
                        logger.debug("Unmergeable attribute {} has multiple values; setting to null",
                                TagUtils.toString(tag));
                    }
                    this.bytes = null;
                    assert unmerged.isEmpty();
                } else {
                    if (null != this.bytes) {
                        unmerged.add(this.bytes);
                        this.bytes = null;
                    }
                    unmerged.add(newBytes);
                    logger.trace("{} elements unmerged: {}", unmerged.size(), unmerged);
                }
            }
        }
        return this;
    }

    public DicomElementI add(final DicomElementI...es) {
        for (final DicomElementI e : es) {
            add(e);
        }
        return this;
    }

    @Override
    public String[] getStrings() {
        //TODO need more works here. get data from byte[]. check code in MergedDicomElement
        return super.getStrings();
    }

    private static final ByteArray[] EMPTY_BA_ARRAY = {};
    public byte[] getBytes() {
        synchronized (this) {
            if (!unmerged.isEmpty()) {
                logger.trace("merging {} for {} {}",
                        new Object[]{unmerged, vr, TagUtils.toString(tag)});
                assert null == bytes;
                final Set<ByteArray> frags = Sets.newLinkedHashSet();
                final byte[] separator = separators.get(vr);
                final boolean isBinaryMerge = BINARY_DELIM == separator;
                final int binaryLength = isBinaryMerge ? binarySizes.get(vr) : 0;
                for (final byte[] bs : unmerged) {
                    Iterables.addAll(frags, isBinaryMerge ? new ByteArray(bs).splitBy(binaryLength)
                            : new ByteArray(bs).split(separator));
                }
                bytes = ByteArray.merge(separator, frags.toArray(EMPTY_BA_ARRAY)).getBytes();
                unmerged.clear();

                logger.trace("merged to {}", isBinaryMerge ? Arrays.toString(bytes) : new String(bytes));
            }
            return bytes;
        }
    }

}
