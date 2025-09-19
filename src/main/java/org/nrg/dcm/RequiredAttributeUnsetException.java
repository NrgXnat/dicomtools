/*
 * dicomtools: org.nrg.dcm.RequiredAttributeUnsetException
 * XNAT http://www.xnat.org
 * Copyright (c) 2017, Washington University School of Medicine
 * All Rights Reserved
 *
 * Released under the Simplified BSD.
 */

package org.nrg.dcm;

import org.nrg.dicom.mizer.objects.DicomObjectI;
import org.nrg.dicomtools.utilities.DicomUtils;

/**
 * @author Kevin A. Archie &lt;karchie@wustl.edu&gt;
 *
 */
public final class RequiredAttributeUnsetException extends DicomContentException {
  private final static long serialVersionUID = 1L;
  
  public RequiredAttributeUnsetException(final DicomObjectI doi, final int tag) {
    super("Required DICOM attribute " + DicomUtils.getAttributeName(doi, tag) + " is unset or empty");
  }
}
