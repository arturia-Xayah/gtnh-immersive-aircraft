package ia.independent.server;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Small JSON writer: no Gson dependency and no non-finite JSON numbers. */
final class Json {
    static Map<String,Object> map(Object... pairs) {
        Map<String,Object> result=new LinkedHashMap<String,Object>();
        for(int i=0;i<pairs.length;i+=2) result.put(String.valueOf(pairs[i]),pairs[i+1]);
        return result;
    }
    static String text(Object value) {
        if(value==null) return "null";
        if(value instanceof String) {
            StringBuilder s=new StringBuilder("\"");
            for(char c:((String)value).toCharArray()) {
                switch(c) {
                    case '\\':s.append("\\\\");break;
                    case '"':s.append("\\\"");break;
                    case '\n':s.append("\\n");break;
                    case '\r':s.append("\\r");break;
                    case '\t':s.append("\\t");break;
                    default:if(c<32)s.append(String.format("\\u%04x",(int)c));else s.append(c);
                }
            }
            return s.append('"').toString();
        }
        if(value instanceof Boolean)return value.toString();
        if(value instanceof Number) {
            double n=((Number)value).doubleValue();
            return Double.isNaN(n)||Double.isInfinite(n)?"null":value.toString();
        }
        StringBuilder s=new StringBuilder();
        if(value instanceof Map) {
            s.append('{');boolean first=true;
            for(Object raw:((Map<?,?>)value).entrySet()) {
                Map.Entry<?,?> e=(Map.Entry<?,?>)raw;
                if(!first)s.append(',');first=false;
                s.append(text(String.valueOf(e.getKey()))).append(':').append(text(e.getValue()));
            }
            return s.append('}').toString();
        }
        if(value instanceof Iterable) {
            s.append('[');boolean first=true;
            for(Object v:(Iterable<?>)value) {if(!first)s.append(',');first=false;s.append(text(v));}
            return s.append(']').toString();
        }
        return text(value.toString());
    }
    static void write(File file,Object data) throws IOException {
        File dir=file.getParentFile();
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create "+dir);
        Path temp=new File(dir,file.getName()+".tmp").toPath();
        Files.write(temp,(text(data)+"\n").getBytes(StandardCharsets.UTF_8));
        try {Files.move(temp,file.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
        catch(AtomicMoveNotSupportedException e) {Files.move(temp,file.toPath(),StandardCopyOption.REPLACE_EXISTING);}
    }
}
