package net.sulvania.link.common;
import com.google.gson.JsonObject;import com.google.gson.JsonParser;import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.util.concurrent.*;
/** Client HTTP asynchrone partagé par Bukkit et Bungee. */
public final class ApiClient {
 private final ExecutorService worker=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"SulvaLink-HTTP");t.setDaemon(true);return t;});
 private volatile String url,secret;private volatile int timeout;
 public ApiClient(String u,String s,int t){configure(u,s,t);}
 public void configure(String u,String s,int t){url=u==null?"":u.trim().replaceAll("/+$","");secret=s==null?"":s;timeout=Math.max(2,Math.min(30,t));}
 public CompletableFuture<Response> post(String path,JsonObject body){return CompletableFuture.supplyAsync(()->send(path,body),worker);}
 private Response send(String path,JsonObject body){HttpURLConnection c=null;try{
  c=(HttpURLConnection)new URL(url+(path.startsWith("/")?path:"/"+path)).openConnection();c.setRequestMethod("POST");c.setConnectTimeout(timeout*1000);c.setReadTimeout(timeout*1000);c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=utf-8");c.setRequestProperty("x-api-key",secret);
  byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(bytes.length);try(OutputStream o=c.getOutputStream()){o.write(bytes);}
  int code=c.getResponseCode();InputStream in=code>=400?c.getErrorStream():c.getInputStream();StringBuilder b=new StringBuilder();if(in!=null)try(BufferedReader r=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){String line;while((line=r.readLine())!=null)b.append(line);}
  JsonObject json=new JsonObject();try{json=new JsonParser().parse(b.toString()).getAsJsonObject();}catch(Exception ignored){}return new Response(code,json,null);
 }catch(Exception e){return new Response(0,new JsonObject(),e.toString());}finally{if(c!=null)c.disconnect();}}
 public void shutdown(){worker.shutdownNow();}
 public static final class Response{public final int status;public final JsonObject json;public final String error;Response(int s,JsonObject j,String e){status=s;json=j;error=e;}public boolean ok(){return status>=200&&status<300&&json.has("ok")&&json.get("ok").getAsBoolean();}}
}