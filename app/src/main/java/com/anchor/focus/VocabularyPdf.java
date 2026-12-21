package com.anchor.focus;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import java.io.OutputStream;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Multi-page A4 export via Storage Access Framework; no storage permission required. */
final class VocabularyPdf {
    private static final ExecutorService WORK=Executors.newSingleThreadExecutor();
    private static final Handler UI=new Handler(Looper.getMainLooper());
    static void export(Activity activity,Uri uri,String notebookName,List<VocabularyStore.Entry> entries){
        WORK.execute(()->{
            String result="PDF saved";
            PdfDocument doc=new PdfDocument();
            try(OutputStream output=activity.getContentResolver().openOutputStream(uri)){
                if(output==null)throw new IllegalStateException("No output stream");
                Layout page=new Layout(doc,notebookName);
                page.line("ANCHOR  /  VOCABULARY LAB",12,0xFF337C68,true,25);
                page.line(notebookName,21,Color.BLACK,true,31);
                page.line(entries.size()+" entries · exported from this device",10,0xFF667C7B,false,29);
                boolean wikimedia=false,legacyLicense=false,wordnet=false;
                for(int i=0;i<entries.size();i++){
                    VocabularyStore.Entry e=entries.get(i);
                    page.ensure(52);page.line((i+1)+".  "+e.term,15,0xFF143A36,true,23);
                    String definition=e.meaning==null||e.meaning.isEmpty()?"Definition pending":e.meaning;
                    page.wrap(definition,11,Color.BLACK,17);
                    if(!e.usage.isEmpty())page.wrap("In your sentence: "+e.usage,10,0xFF4B625C,16);
                    if(!e.context.isEmpty())page.wrap(e.context,10,0xFF4B625C,16);
                    if(!e.tone.isEmpty())page.wrap("Tone: "+e.tone,10,0xFF4B625C,16);
                    if(e.example!=null&&!e.example.isEmpty())page.wrap("Example: "+e.example,10,0xFF4B625C,16);
                    if(e.source!=null&&!e.source.isEmpty())page.wrap("Source: "+e.source,9,0xFF697772,14);
                    wikimedia|=e.source!=null && e.source.contains("CC BY-SA 4.0");
                    legacyLicense|=e.source!=null && e.source.contains("CC BY-SA 3.0");
                    wordnet|=e.source!=null && e.source.contains("WordNet");
                    page.y+=11;
                }
                if(wikimedia)page.wrap("Adapted dictionary entries credited above are licensed under CC BY-SA 4.0. English Wiktionary data was extracted by Kaikki.org. https://creativecommons.org/licenses/by-sa/4.0/",9,0xFF4B625C,14);
                if(legacyLicense)page.wrap("Wiktionary entries obtained through Free Dictionary API and marked CC BY-SA 3.0 retain that license. https://creativecommons.org/licenses/by-sa/3.0/",9,0xFF4B625C,14);
                if(wordnet)try(java.io.InputStream input=activity.getAssets().open("vocabulary/WordNet-LICENSE.txt");
                               java.util.Scanner scanner=new java.util.Scanner(input,"UTF-8")){
                    while(scanner.hasNextLine())page.wrap(scanner.nextLine(),8,0xFF4B625C,12);
                }
                page.finish();doc.writeTo(output);
            }catch(Exception e){result="PDF export failed. Try another destination.";}finally{doc.close();}
            String msg=result;UI.post(()->Toast.makeText(activity,msg,Toast.LENGTH_LONG).show());
        });
    }
    private static final class Layout {
        final PdfDocument pdf;final String title;PdfDocument.Page page;Canvas c;Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);int number=0;float y=49;
        Layout(PdfDocument doc,String notebook){pdf=doc;title=notebook;open();}
        void open(){page=pdf.startPage(new PdfDocument.PageInfo.Builder(595,842,++number).create());c=page.getCanvas();y=48;
            paint.setColor(0xFFB2C8BE);paint.setStrokeWidth(1);c.drawLine(42,809,553,809,paint);
            paint.setTextSize(9);paint.setColor(0xFF697772);paint.setTypeface(Typeface.DEFAULT);c.drawText("Anchor Vocabulary · "+number,42,824,paint);
        }
        void finish(){if(page!=null){pdf.finishPage(page);page=null;}}
        void ensure(float height){if(y+height>792){finish();open();}}
        void line(String text,int size,int color,boolean bold,float advance){
            ensure(advance);paint.setTextSize(size);paint.setColor(color);paint.setTypeface(bold?Typeface.create(Typeface.DEFAULT,Typeface.BOLD):Typeface.DEFAULT);
            // Wrap all long titles and phrases to stay inside page bounds.
            int from=0;String safe=text==null?"":text.replace('\n',' ');
            while(from<safe.length()){
                int count=paint.breakText(safe,from,safe.length(),true,511,null);
                if(count<=0)break;int end=Math.min(safe.length(),from+count);
                if(end<safe.length()){int space=safe.lastIndexOf(' ',end);if(space>from)end=space;}
                ensure(advance);String segment=safe.substring(from,end).trim();c.drawText(segment,42,y,paint);y+=advance;from=end;while(from<safe.length()&&safe.charAt(from)==' ')from++;
            }
            if(safe.isEmpty())y+=advance;
        }
        void wrap(String text,int size,int color,int advance){line(text,size,color,false,advance);}
    }
}
