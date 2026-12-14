package ge.usltd.portalcapture;

import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.util.Base64;
import org.json.*;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** A local WebSocket client. Only connects to this app's own WebView socket. */
final class Cdp implements Closeable {
    interface Sink { void record(String kind, Object data); }
    private final String socketName = "webview_devtools_remote_" + android.os.Process.myPid();
    private final Sink sink;
    private final SecureRandom rng = new SecureRandom();
    private final AtomicInteger ids = new AtomicInteger();
    private final ConcurrentHashMap<Integer,JSONObject> pending = new ConcurrentHashMap<>();
    private volatile LocalSocket socket;
    private volatile boolean closed;
    private InputStream in;
    private OutputStream out;
    Cdp(Sink sink) { this.sink = sink; }
    private LocalSocket connect() throws IOException {
        LocalSocket s = new LocalSocket();
        try { s.connect(new LocalSocketAddress(socketName, LocalSocketAddress.Namespace.ABSTRACT)); s.setSoTimeout(2500); return s; }
        catch(IOException e) { s.close(); throw e; }
    }
    private static String line(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c; while((c=in.read())!=-1 && c!='\n') { if(c!='\r') b.write(c); if(b.size()>65536) throw new IOException("HTTP line too long"); }
        if(c==-1) throw new EOFException(); return b.toString("UTF-8");
    }
    private static byte[] read(InputStream in,int n) throws IOException {
        byte[] b=new byte[n]; int p=0; while(p<n) { int r=in.read(b,p,n-p); if(r<0) throw new EOFException(); p+=r; } return b;
    }
    private JSONArray targets() throws Exception {
        try(LocalSocket s=connect()) {
            OutputStream o=s.getOutputStream(); InputStream i=new BufferedInputStream(s.getInputStream());
            o.write("GET /json/list HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.US_ASCII)); o.flush();
            String status=line(i), h; int len=-1;
            if(!status.contains(" 200 ")) throw new IOException(status);
            while(!(h=line(i)).isEmpty()) if(h.toLowerCase(java.util.Locale.ROOT).startsWith("content-length:")) len=Integer.parseInt(h.substring(15).trim());
            if(len<0 || len>2000000) throw new IOException("Unexpected DevTools response length: "+len);
            return new JSONArray(new String(read(i,len),StandardCharsets.UTF_8));
        }
    }
    void attach() throws Exception {
        String ws=null; Exception last=null;
        for(int i=0;i<20 && !closed;i++) {
            try {
                JSONArray a=targets();
                for(int j=0;j<a.length();j++) { JSONObject t=a.getJSONObject(j); if("page".equals(t.optString("type"))) { ws=t.optString("webSocketDebuggerUrl",null); if(ws!=null) break; } }
                if(ws!=null) break;
            } catch(Exception e) { last=e; }
            Thread.sleep(150);
        }
        if(ws==null || closed) throw new IOException("Own WebView DevTools target unavailable",last);
        URI u=URI.create(ws); String path=u.getRawPath(); if(u.getRawQuery()!=null) path+="?"+u.getRawQuery();
        socket=connect(); if(closed) { socket.close(); throw new IOException("Capture stopped"); }
        in=new BufferedInputStream(socket.getInputStream()); out=socket.getOutputStream();
        byte[] nonce=new byte[16]; rng.nextBytes(nonce); String key=Base64.encodeToString(nonce,Base64.NO_WRAP);
        String req="GET "+path+" HTTP/1.1\r\nHost: localhost\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: "+key+"\r\nSec-WebSocket-Version: 13\r\n\r\n";
        out.write(req.getBytes(StandardCharsets.US_ASCII)); out.flush();
        String status=line(in), h, accept=""; if(!status.contains(" 101 ")) throw new IOException(status);
        while(!(h=line(in)).isEmpty()) if(h.toLowerCase(java.util.Locale.ROOT).startsWith("sec-websocket-accept:")) accept=h.substring(h.indexOf(':')+1).trim();
        String expected=Base64.encodeToString(MessageDigest.getInstance("SHA-1").digest((key+"258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII)),Base64.NO_WRAP);
        if(!expected.equals(accept)) throw new IOException("Invalid WebSocket handshake");
        JSONObject opts=new JSONObject().put("maxTotalBufferSize",10000000).put("maxResourceBufferSize",2000000).put("maxPostDataSize",1000000);
        int id=send("Network.enable",opts);
        while(!closed) { JSONObject r=receive(); if(r.optInt("id")==id) { if(r.has("error")) throw new IOException(r.toString()); pending.remove(id); break; } handle(r); }
        socket.setSoTimeout(0);
        sink.record("cdp_ready", "Network.enable acknowledged before portal navigation");
    }
    private synchronized void frame(int op,byte[] bytes) throws IOException {
        if(closed) throw new IOException("Closed"); int n=bytes.length;
        out.write(0x80|op);
        if(n<126) out.write(0x80|n); else if(n<=65535) { out.write(0x80|126); out.write(n>>>8); out.write(n); } else { out.write(0x80|127); for(int i=7;i>=0;i--) out.write((int)(((long)n) >>> (8*i))); }
        byte[] mask=new byte[4]; rng.nextBytes(mask); out.write(mask);
        byte[] b=bytes.clone(); for(int i=0;i<n;i++) b[i]^=mask[i&3]; out.write(b); out.flush();
    }
    private int send(String method,JSONObject params) throws Exception {
        int id=ids.incrementAndGet(); JSONObject cmd=new JSONObject().put("id",id).put("method",method).put("params",params);
        pending.put(id,cmd); frame(1,cmd.toString().getBytes(StandardCharsets.UTF_8)); return id;
    }
    private JSONObject receive() throws Exception {
        ByteArrayOutputStream msg=new ByteArrayOutputStream(); boolean started=false;
        while(!closed) {
            int a=in.read(), b=in.read(); if(a<0||b<0) throw new EOFException(); int op=a&15; long len=b&127;
            if(len==126) { byte[] x=read(in,2); len=((x[0]&255)<<8)|(x[1]&255); } else if(len==127) { len=0; for(byte x:read(in,8)) len=(len<<8)|(x&255); }
            if(len<0||len>12000000||msg.size()+len>12000000) throw new IOException("Frame too large");
            byte[] mask=(b&128)!=0?read(in,4):null, body=read(in,(int)len);
            if(mask!=null) for(int i=0;i<body.length;i++) body[i]^=mask[i&3];
            if(op==8) throw new EOFException("WebSocket closed"); if(op==9) { frame(10,body); continue; } if(op==10) continue;
            if(op==1) started=true; else if(op!=0 || !started) throw new IOException("Unexpected WebSocket frame");
            msg.write(body); if((a&128)!=0) return new JSONObject(msg.toString("UTF-8"));
        }
        throw new EOFException();
    }
    private void handle(JSONObject event) throws Exception {
        if(event.has("id")) {
            JSONObject cmd=pending.remove(event.optInt("id"));
            if(cmd!=null) sink.record("cdp_result",new JSONObject().put("command",cmd).put("reply",event)); return;
        }
        String method=event.optString("method"); if(!method.startsWith("Network.")) return;
        // Avoid excessive chunk/timing events, but retain HTTP request/response metadata.
        if(method.equals("Network.dataReceived")) return;
        sink.record("cdp_event",event);
        JSONObject p=event.optJSONObject("params"); if(p==null) return;
        String id=p.optString("requestId"); if(id.isEmpty()) return;
        if(method.equals("Network.requestWillBeSent")) {
            JSONObject r=p.optJSONObject("request"); if(r!=null && r.optBoolean("hasPostData") && !r.has("postData")) send("Network.getRequestPostData",new JSONObject().put("requestId",id));
        } else if(method.equals("Network.loadingFinished") && p.optDouble("encodedDataLength",0)<2000000) {
            send("Network.getResponseBody",new JSONObject().put("requestId",id));
        }
    }
    void listen() throws Exception { while(!closed) handle(receive()); }
    public void close() { closed=true; LocalSocket s=socket; if(s!=null) try {s.close();}catch(IOException ignored){} }
}
