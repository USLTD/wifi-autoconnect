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
    @Override public void draw(Canvas c){Rect b=getBounds();float side=Math.min(Math.min(b.width(),b.height()),size);if(side<=0)return;c.save();c.translate(b.exactCenterX()-side/2f,b.exactCenterY()-side/2f);c.scale(side/24f,side/24f);
        switch(kind){
            case "wifi":c.drawArc(-1,6,25,32,225,90,false,p);c.drawArc(3,10,21,28,225,90,false,p);c.drawArc(7,14,17,24,225,90,false,p);c.drawCircle(12,19,1,p);break;
            case "settings":c.drawCircle(12,12,7,p);c.drawCircle(12,12,2.7f,p);for(int i=0;i<8;i++){c.save();c.rotate(i*45,12,12);path(c,12,2,12,5);c.restore();}break;
            case "check":path(c,4,12,9,17,20,6);break;
            case "close":path(c,6,6,18,18);path(c,6,18,18,6);break;
            case "clock":c.drawCircle(12,12,9,p);path(c,12,6,12,12,16,14);break;
            case "refresh":c.drawArc(4,4,20,20,35,285,false,p);path(c,19,3,19,9,13,9);break;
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
            case "home":path(c,3,11,12,3,21,11);path(c,5,10,5,21,10,21,10,15,14,15,14,21,19,21,19,10);break;
            case "layers":path(c,3,8,12,3,21,8,12,13,3,8);path(c,3,12,12,17,21,12);path(c,3,16,12,21,21,16);break;
            case "boot":c.drawArc(4,4,20,20,-40,285,false,p);path(c,12,2,12,11);break;
            case "download":path(c,12,3,12,15);path(c,7,10,12,15,17,10);path(c,4,15,4,21,20,21,20,15);break;
            case "upload":path(c,12,16,12,4);path(c,7,9,12,4,17,9);path(c,4,15,4,21,20,21,20,15);break;
            case "filter":path(c,3,5,21,5,14,13,14,20,10,18,10,13,3,5);break;
            case "up":path(c,6,14,12,8,18,14);break;
            case "down":path(c,6,10,12,16,18,10);break;
            case "bottom":path(c,5,8,12,15,19,8);path(c,4,20,20,20);break;
            case "chevron":path(c,9,5,16,12,9,19);break;
            case "clipboard":rect(c,5,5,19,22);rect(c,8,2,16,7);path(c,8,12,16,12);path(c,8,16,16,16);break;
            case "link":c.drawRoundRect(2,8,13,16,4,4,p);c.drawRoundRect(11,8,22,16,4,4,p);path(c,8,12,16,12);break;
            case "lock":rect(c,5,10,19,21);c.drawArc(8,3,16,15,180,180,false,p);path(c,12,14,12,17);break;
            case "network":rect(c,9,2,15,8);rect(c,2,16,8,22);rect(c,16,16,22,22);path(c,12,8,12,12,5,12,5,16);path(c,12,12,19,12,19,16);break;
            case "browser":rect(c,2,3,22,21);path(c,2,8,22,8);path(c,5,5,6,5);path(c,9,5,10,5);break;
            case "moon":path(c,17,3,13,4,9,8,8,12,10,16,14,18,19,17,21,15,20,19,16,22,10,22,5,19,2,14,3,8,7,4,12,2,17,3);break;
            case "info":c.drawCircle(12,12,9,p);path(c,12,11,12,17);c.drawCircle(12,7,0.7f,p);break;
            case "package":path(c,3,7,12,2,21,7,21,17,12,22,3,17,3,7,12,12,21,7);path(c,12,12,12,22);path(c,7,5,16,10);break;
            case "trash":path(c,3,6,21,6);path(c,9,6,9,3,15,3,15,6);path(c,6,6,7,21,17,21,18,6);path(c,10,10,10,17);path(c,14,10,14,17);break;
            default:c.drawCircle(12,12,8,p);break;
        }c.restore();}
    @Override public void setAlpha(int a){p.setAlpha(a);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    @Override public int getIntrinsicWidth(){return size;}
    @Override public int getIntrinsicHeight(){return size;}
}
