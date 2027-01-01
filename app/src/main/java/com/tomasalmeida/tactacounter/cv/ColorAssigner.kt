package com.tomasalmeida.tactacounter.cv

import com.tomasalmeida.tactacounter.model.TactaColor
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val SIGMA = 5.0
private fun hueDist(a: Double,b: Double):Double { val d=kotlin.math.abs(a-b)%360; return if(d>180)360-d else d }
private fun weight(c:Double)=min(1.0,max(.05,(c-20)/60))
private fun groupHue(group:List<Candidate>):Double { val sw=group.sumOf { weight(it.ring.chroma) }; val x=group.sumOf { cos(Math.toRadians(it.ring.hue))*weight(it.ring.chroma) }; val y=group.sumOf { sin(Math.toRadians(it.ring.hue))*weight(it.ring.chroma) }; return (Math.toDegrees(kotlin.math.atan2(y,x))+360)%360 }

/** Source hue histogram, peak mass filtering, chroma-plane purple/pink split, and injective palette naming. */
internal fun assignColors(points: List<Candidate>): List<TactaColor> {
    if(points.isEmpty()) return emptyList()
    val histogram=DoubleArray(360); val weights=points.map { weight(it.ring.chroma) }
    points.forEachIndexed { k,c -> for(d in -15..15) histogram[((c.ring.hue.roundToInt()+d+720)%360)] += weights[k]*exp(-d*d/(2*SIGMA*SIGMA)) }
    var peaks=(0..359).filter { i -> histogram[i]>0 && (1..6).all { d -> histogram[i] >= histogram[(i+d)%360] && histogram[i] > histogram[(i-d+360)%360] } }
    val masses=DoubleArray(peaks.size)
    for(i in 0..359){val nearest=peaks.indices.minByOrNull { hueDist(peaks[it].toDouble(),i.toDouble()) }; if(nearest!=null)masses[nearest]+=histogram[i]}
    // 1.5 rather than the web app's 4: real boards can show only 2-3 points of a color, and 4 drops them.
    val minMass=max(1.5,weights.sum()*.03); peaks=peaks.filterIndexed { i,_ -> masses[i]/(sqrt(2*Math.PI)*SIGMA)>=minMass }
    // Too few points to form any peak: name each by its own hue.
    if(peaks.isEmpty()) return points.map { c -> TactaColor.entries.minBy { hueDist(c.ring.hue,it.hue.toDouble()) } }
    while(peaks.size>TactaColor.entries.size){ val sorted=peaks.sorted(); var bi=0;var bd=999.0; for(i in sorted.indices){val d=hueDist(sorted[i].toDouble(),sorted[(i+1)%sorted.size].toDouble());if(d<bd){bd=d;bi=i}}; peaks=sorted.toMutableList().also{it.removeAt(bi)} }
    var groups=peaks.map { mutableListOf<Candidate>() }
    for(c in points){var k=0;for(j in 1 until peaks.size)if(hueDist(c.ring.hue,peaks[j].toDouble())<hueDist(c.ring.hue,peaks[k].toDouble()))k=j;if(k<groups.size)groups[k].add(c)}
    groups=groups.filter { it.isNotEmpty() }.toMutableList()
    // The bound is re-read because a split adds a group, which must not push the last one out of range.
    var next=0
    while(next<groups.size && groups.size<6){val k=next++;val g=groups[k];if(g.size<16)continue
        val pts=g.map { c -> val a=Math.toRadians(c.ring.hue); (c.ring.chroma*cos(a)) to (c.ring.chroma*sin(a)) }
        val mx=pts.map{it.first}.average();val my=pts.map{it.second}.average();var xx=0.0;var yy=0.0;var xy=0.0
        pts.forEach{(x,y)->xx+=(x-mx)*(x-mx);yy+=(y-my)*(y-my);xy+=(x-mx)*(y-my)}
        val angle=.5*kotlin.math.atan2(2*xy,xx-yy);val ux=cos(angle);val uy=sin(angle);var labels=pts.map{if((it.first-mx)*ux+(it.second-my)*uy>0)1 else 0}
        var ca=0.0 to 0.0;var cb=0.0 to 0.0
        repeat(20){val aa=pts.indices.filter{labels[it]==0};val bb=pts.indices.filter{labels[it]==1};if(aa.isEmpty()||bb.isEmpty())return@repeat;ca=aa.map{pts[it].first}.average() to aa.map{pts[it].second}.average();cb=bb.map{pts[it].first}.average() to bb.map{pts[it].second}.average();val next=pts.map{if((it.first-ca.first)*(it.first-ca.first)+(it.second-ca.second)*(it.second-ca.second)<=(it.first-cb.first)*(it.first-cb.first)+(it.second-cb.second)*(it.second-cb.second))0 else 1};if(next==labels)return@repeat;labels=next}
        val a=g.filterIndexed{i,_->labels[i]==0};val b=g.filterIndexed{i,_->labels[i]==1};if(a.size<8||b.size<8)continue
        val rms=sqrt(pts.indices.sumOf { i -> val center=if(labels[i]==0)ca else cb;(pts[i].first-center.first)*(pts[i].first-center.first)+(pts[i].second-center.second)*(pts[i].second-center.second) }/pts.size).coerceAtLeast(1e-6)
        val sep=hypot(ca.first-cb.first,ca.second-cb.second)/rms;val hg=hueDist(groupHue(a),groupHue(b));if(sep<3||hg<7||min(a.map{it.ring.chroma}.average(),b.map{it.ring.chroma}.average())<60)continue
        val attempt=groups.toMutableList().also{it.removeAt(k);it.add(k,b.toMutableList());it.add(k,a.toMutableList())};val names=namePeaks(attempt.map(::groupHue))
        if(attempt.indices.all { hueDist(groupHue(attempt[it]),names[it].hue.toDouble())<=2.2*names[it].spread })groups=attempt
    }
    val names=namePeaks(groups.map(::groupHue));return points.map { point -> val i=groups.indexOfFirst { group -> group.any { it === point } }; names.getOrNull(i) ?: TactaColor.ORANGE }
}

private fun namePeaks(hues:List<Double>):List<TactaColor>{var best=emptyList<TactaColor>();var cost=Double.POSITIVE_INFINITY
    fun search(i:Int,used:MutableSet<TactaColor>,current:MutableList<TactaColor>,c:Double){if(c>=cost)return;if(i==hues.size){cost=c;best=current.toList();return};for(color in TactaColor.entries)if(color !in used){val d=hueDist(hues[i],color.hue.toDouble())/color.spread;used.add(color);current.add(color);search(i+1,used,current,c+d*d);current.removeAt(current.lastIndex);used.remove(color)}}
    search(0,mutableSetOf(),mutableListOf(),0.0);return best
}
