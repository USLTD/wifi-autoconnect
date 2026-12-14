package ge.usltd.autoconnect;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Small dependency-free, density-aware outline icons. */
final class UiIcon extends Drawable {
    private final String kind;
    private final int size;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    UiIcon(String kind,int color,int size){this.kind=kind;this.size=size;p.setColor(color);p.setStrokeWidth(1.8f);p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
    private void path(Canvas c,float... xy){Path a=new Path();a.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)a.lineTo(xy[i],xy[i+1]);c.drawPath(a,p);}
    private void rect(Canvas c,float l,float t,float r,float b){c.drawRoundRect(l,t,r,b,2,2,p);}
    @Override public void draw(Canvas c){Rect b=getBounds();c.save();c.translate(b.left,b.top);c.scale(b.width()/24f,b.height()/24f);
        switch(kind){
            case "wifi":c.drawArc(1,2,23,24,222,96,false,p);c.drawArc(5,7,19,21,222,96,false,p);c.drawArc(9,12,15,18,222,96,false,p);c.drawCircle(12,19,1,p);break;
            case "settings":c.drawCircle(12,12,7,p);c.drawCircle(12,12,2.7f,p);for(int i=0;i<8;i++){c.save();c.rotate(i*45,12,12);path(c,12,2,12,5);c.restore();}break;
            case "check":path(c,4,12,9,17,20,6);break;
            case "close":path(c,6,6,18,18);path(c,6,18,18,6);break;
            case "clock":c.drawCircle(12,12,9,p);path(c,12,6,12,12,16,14);break;
            case "refresh":c.drawArc(4,4,20,20,30,290,false,p);path(c,19,3,19,9,13,9);break;
            case "power":c.drawArc(4,4,20,20,-45,270,false,p);path(c,12,2,12,12);break;
            case "bolt":path(c,13,2,5,14,11,14,10,22,19,10,13,10,13,2);break;
            case "shield":path(c,12,3,20,6,20,13,17,18,12,21,7,18,4,13,4,6,12,3);path(c,8,12,11,15,16,9);break;
            case "battery":rect(c,2,6,20,18);path(c,22,10,22,14);path(c,5,9,5,15,12,15);break;
            case "globe":c.drawCircle(12,12,9,p);c.drawOval(8,3,16,21,p);path(c,3,12,21,12);break;
            case "pulse":path(c,2,12,7,12,10,5,14,19,17,12,22,12);break;
            case "terminal":rect(c,2,4,22,20);path(c,5,8,10,12,5,16);path(c,13,16,19,16);break;
            case "copy":rect(c,8,8,21,21);path(c,16,5,16,3,3,3,3,16,5,16);break;
            case "save":path(c,12,3,12,15,7,10);path(c,12,15,17,10);path(c,3,15,3,21,21,21,21,15);break;
            case "camera":path(c,3,7,7,7,9,4,15,4,17,7,21,7,21,20,3,20,3,7);c.drawCircle(12,13,4,p);break;
            case "pin":c.drawCircle(12,9,3,p);c.drawArc(4,1,20,17,150,240,false,p);path(c,5,13,12,22,19,13);break;
            case "bell":path(c,4,18,6,15,6,9,8,5,12,3,16,5,18,9,18,15,20,18,4,18);c.drawArc(9,17,15,23,0,180,false,p);break;
            case "signal":path(c,4,20,4,16);path(c,9,20,9,12);path(c,14,20,14,8);path(c,19,20,19,4);break;
            case "plane":path(c,12,3,12,21);path(c,12,8,3,15,3,17,12,14,21,17,21,15,12,8);path(c,8,22,12,19,16,22);break;
            case "trash":path(c,3,6,21,6);path(c,9,6,9,3,15,3,15,6);path(c,6,6,7,21,17,21,18,6);path(c,10,10,10,17);path(c,14,10,14,17);break;
        }c.restore();}
    @Override public void setAlpha(int a){p.setAlpha(a);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    @Override public int getIntrinsicWidth(){return size;}
    @Override public int getIntrinsicHeight(){return size;}
}
