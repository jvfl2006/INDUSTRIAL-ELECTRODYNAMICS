package io.github.jvfl2006.industrialelectrodynamics.visual;
public interface CableVisualPart {
    void ied$refreshVisual();
    CableVisual ied$visualSnapshot();
    void ied$remoteAppearance(boolean insulationFailed,boolean conductorFailed);
}
