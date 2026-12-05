package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Pure placement geometry and material accounting, matching legacy span rules.
 * The physical length used by the resistance/thermal model remains separate. */
public record CablePlacementPlan(float span,int items) {
    public static CablePlacementPlan plan(double distance,float maxSpan,float itemsPerMetre){
        if(!Double.isFinite(distance)||distance<=0||!Float.isFinite(maxSpan)||maxSpan<=0
            ||!Float.isFinite(itemsPerMetre)||itemsPerMetre<=0)
            throw new IllegalArgumentException("invalid cable placement geometry");
        float span=(float)distance;
        if(!Float.isFinite(span)||span>maxSpan)throw new IllegalArgumentException("span exceeds limit");
        float demand=span*itemsPerMetre;
        if(!Float.isFinite(demand)||demand>=Integer.MAX_VALUE)throw new IllegalArgumentException("item count overflow");
        return new CablePlacementPlan(span,Math.max(Math.round(demand),1));
    }
}
