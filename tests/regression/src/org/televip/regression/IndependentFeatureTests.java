package org.televip.regression;

import android.content.Context;
import com.my.televip.Database.LocalStateStore;
import com.my.televip.features.messages.LocalData;
import com.my.televip.features.other.BooleanFieldScope;
import com.my.televip.settings.SettingsSearch;
import com.my.televip.Configs.ConfigManager;
import com.my.televip.messages.MessageStorage;
import com.my.televip.logging.Logger;
import com.my.televip.virtuals.messenger.MessagesStorage;
import com.my.televip.virtuals.tgnet.NativeByteBuffer;
import com.my.televip.virtuals.tgnet.TLRPC;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

final class IndependentFeatureTests {
    private static int checks;
    private static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
    private interface Throwing {void run()throws Exception;}
    private static void rejects(Throwing call,String why)throws Exception {try{call.run();}catch(Exception expected){checks++;return;}throw new AssertionError(why);}
    public static class Parent {private boolean inherited=true;}
    public static final class Flags extends Parent {public boolean blocked=true,already=false;public int wrong;public static boolean global=true;}
    private static LocalStateStore.Record row(long account,long dialog,int id,int date,String text){return new LocalStateStore.Record(account,dialog,id,date,1000+id,text,new byte[16]);}
    private static byte[] backup(LocalStateStore store,long account)throws Exception {ByteArrayOutputStream out=new ByteArrayOutputStream();store.exportBackup(out,account);return out.toByteArray();}
    private static int restore(LocalStateStore store,byte[] data,long account)throws Exception{return store.importBackup(new ByteArrayInputStream(data),account);}
    static int run(Context context)throws Exception {
        checks=0;
        Locale old=Locale.getDefault();try{Locale.setDefault(new Locale("tr","TR"));
            check(SettingsSearch.matches("HISTORY local","Local History","Messages"),"word/case search");
            check(SettingsSearch.matches("阅读 位置","本地阅读位置",null),"Chinese search");
            check(!SettingsSearch.matches("history remote","Local history"),"all words required");
            check(SettingsSearch.matches("  ",null,"anything"),"empty query");
        }finally{Locale.setDefault(old);}
        rejects(()->{java.io.Reader input=new com.my.televip.Database.BoundedJsonInput(new StringReader("\""+String.join("",Collections.nCopies(100,"x"))+"\""),64);while(input.read()!=-1){};},"large JSON token accepted");
        BooleanFieldScope scope=new BooleanFieldScope();Flags flags=new Flags();Object outer=new Object(),inner=new Object();
        scope.enter(outer);scope.clear(flags,"blocked");scope.clear(flags,"inherited");scope.clear(flags,"already");
        check(!flags.blocked&&!flags.already,"scope clear");scope.enter(inner);scope.clear(flags,"blocked");scope.exit(inner);
        check(!flags.blocked,"nested restored too early");rejects(()->scope.clear(flags,"wrong"),"nonboolean accepted");
        rejects(()->scope.clear(flags,"global"),"static accepted");scope.exit(outer);
        check(flags.blocked&&!flags.already&&Flags.global,"scope restoration changed defaults");
        scope.enter(outer);scope.clear(flags,"blocked");rejects(()->scope.exit(inner),"unbalanced accepted");check(flags.blocked,"mismatch lost restoration");
        scope.enter(outer);scope.clear(flags,"blocked");Thread worker=new Thread(()->scope.exit(outer));worker.start();worker.join();
        check(!flags.blocked,"scope leaked across threads");scope.exit(outer);check(flags.blocked,"owner thread restoration");

        File dir=new File(context.getCacheDir(),"local-"+UUID.randomUUID());check(dir.mkdirs(),"create fixture");
        File path=new File(dir,"state.db");LocalStateStore store=new LocalStateStore(context,path.toString());
        byte[] original;
        try {
            check(store.save(row(101,-20,7,100,"中文 🐈\nfirst")),"initial insert");
            check(!store.save(row(101,-20,7,101,"changed")),"duplicate replaced first copy");
            check(store.save(row(202,-20,7,100,"other account")),"account isolation");
            check(store.save(row(101,-21,7,100,"other dialog")),"dialog isolation");
            original=backup(store,101);String json=new String(original,StandardCharsets.UTF_8);
            check(!json.contains("other account"),"backup exposed another account");
            check(restore(store,original,101)==0,"duplicate import");
            LocalStateStore initial=store; rejects(()->restore(initial,original,303),"foreign account accepted");
            store.forgetRange(101,-88,90,110);
            check(!store.save(row(101,-88,1,100,"range deleted")),"range tombstone missing");
            check(store.save(row(101,-88,2,111,"outside range")),"range removed unrelated date");
            store.forget(101,-88,Collections.singletonList(2));
            store.forget(101,-20,Collections.singletonList(7));
            check(restore(store,original,101)==0&&store.records(101).size()==1,"old backup resurrected forgotten record");
            store.clearDialog(101,-21,150);check(!store.save(row(101,-21,8,120,"old")),"clear cutoff ignored");
            check(store.save(row(101,-21,8,151,"new")),"new post-clear message rejected");
            store.savePosition(101,-21,0,90,70);store.savePosition(101,-21,0,80,60);store.savePosition(101,-21,3,50,40);
            check(store.position(101,-21,0).read==90&&store.position(101,-21,0).scroll==60,"reading high-water/scroll");
            check(store.position(101,-21,3).scroll==40&&store.position(202,-21,0)==null,"topic/account positions");
            store.close();store=new LocalStateStore(context,path.toString());store.loadPositions();
            check(store.position(101,-21,3).scroll==40,"positions lost after reopen");
            LocalStateStore active=store;
            for(String bad:new String[]{json.replace("\"version\":1","\"version\":2"),json.replace("\"mid\":7","\"mid\":7.5"),json+"x",json.replace("\"date\":100","\"date\":2147483648")}){
                int before=store.records(101).size();rejects(()->restore(active,bad.getBytes(StandardCharsets.UTF_8),101),"invalid backup accepted");
                check(store.records(101).size()==before,"failed import mutated archive");
            }
            LocalStateStore.Session prior=store.session(101);store.revokeAccount(101);
            check(!store.save(prior,row(101,-22,99,200,"late")),"logout accepted queued write");
            LocalStateStore.Session during=store.session(101);
            store.finishAccountCleanup(101);check(store.records(101).isEmpty()&&store.position(101,-21,0)==null,"logout left data");
            check(!store.save(prior,row(101,-22,99,200,"late")),"cleanup revived old token");
            check(!store.save(during,row(101,-22,99,200,"late")),"cleanup revived a revoked-period token");
            check(store.save(store.session(101),row(101,-22,100,201,"new login")),"fresh login cannot record");
            check(store.records(202).size()==1,"logout erased other account");
            rejects(()->active.exportBackup(new OutputStream(){public void write(int value)throws IOException{throw new IOException("expected");}},101),"failed stream swallowed");
            check(store.records(101).size()==1,"failed export changed database");
        }finally{store.close();context.deleteDatabase(path.toString());}
        LocalStateStore empty=new LocalStateStore(context,new File(dir,"import.db").toString());
        try{LocalStateStore clean=empty;
            byte[] invalid=new String(original,StandardCharsets.UTF_8).replace("\"version\":1","\"version\":2").getBytes(StandardCharsets.UTF_8);
            rejects(()->restore(clean,invalid,101),"invalid header committed inserted rows");check(empty.records(101).isEmpty(),"import rollback left earlier valid rows");
            // Simulate a still-logged-in account becoming inactive during parsing and at commit.
            for(int stopAfter:new int[]{1,2}){
                try {
                    clean.importBackup(new ByteArrayInputStream(original),clean.session(101),
                            ()->clean.usage(101).accountEntries<stopAfter);
                    throw new AssertionError("cancelled import committed after "+stopAfter+" rows");
                }catch(IOException cancelled){
                    check(clean.records(101).isEmpty()&&clean.usage(101).totalBytes==0,
                            "cancelled import retained rows or stale totals");
                }
            }
            check(restore(empty,original,101)==2,"Unicode round trip count");
            check(empty.records(101).stream().anyMatch(r->r.text.equals("中文 🐈\nfirst")),"Unicode lost");
            check(empty.save(row(202,-20,7,100,"isolated")),"other account insert failed");
            check(empty.clearArchiveDialog(101,-20)==1&&empty.usage(101).accountEntries==1,
                    "dialog cleanup affected the wrong rows");
            check(restore(empty,original,101)==0&&!empty.save(row(101,-20,7,100,"late")),
                    "dialog cleanup undone by an old backup or queued capture");
            check(empty.clearArchive(101)==1&&empty.usage(101).accountEntries==0,
                    "account cleanup left stale usage");
            check(restore(empty,original,101)==0&&empty.usage(202).accountEntries==1,
                    "account cleanup restored old messages or affected another account");
            check(empty.save(row(101,-20,8,100,"中文 100%_"))&&empty.save(row(101,-20,9,100,"中文 ÉCOLE")),
                    "cleanup blocked new messages");
            check(empty.browse(101,"中文",0,1).get(0).id==9&&empty.browse(101,"中文",1,1).get(0).id==8,
                    "Chinese search pagination failed");
            check(empty.browse(101,"中文 école",0,10).size()==1&&empty.browse(101,"%_",0,10).size()==1,
                    "Unicode case folding or literal wildcard search regressed");
            android.os.CancellationSignal cancelled=new android.os.CancellationSignal();
            cancelled.cancel();
            try {clean.browse(101,"中文",0,1,cancelled);throw new AssertionError("stale query ran");}
            catch(android.os.OperationCanceledException expected){checks++;}
            LocalStateStore.Usage before=empty.usage(101);
            check(empty.usage(101)==before&&before.accountEntries==2,"pagination totals not reused");
            // The backup above already contained (-21, 7). Account cleanup must block it
            // even when its payload changes, but a new ID must count toward usage.
            check(!empty.save(new LocalStateStore.Record(101,-21,7,100,1001,"",new byte[512])),
                    "account cleanup accepted a late copy of a removed message");
            check(empty.save(new LocalStateStore.Record(101,-21,8,100,1001,"",new byte[512])),
                    "new message in cleared dialog was rejected");
            check(empty.usage(101).accountBytes==before.accountBytes+512&&empty.usage(101).accountEntries==3,
                    "capture left stale usage");
            check(empty.topDialogs(101,1).get(0).dialog==-21,"largest dialog excluded by message count");
            empty.revokeAccount(101);empty.close();empty=new LocalStateStore(context,new File(dir,"import.db").toString());
            check(empty.records(101).isEmpty(),"persisted logout cleanup lost");
        }finally{empty.close();context.deleteDatabase(new File(dir,"import.db").toString());}
        // Use the isolated regression application's store so the production capture fast path runs.
        LocalStateStore full=LocalData.store();
        android.os.HandlerThread thread=new android.os.HandlerThread("capture-fixture");thread.start();
        boolean archived=ConfigManager.durableDeletedMessages.isEnable(),retained=ConfigManager.showDeletedMessages.isEnable();
        try{
            byte[] large=new byte[LocalStateStore.MAX_PAYLOAD];
            for(int n=1;n<=15;n++)check(full.save(new LocalStateStore.Record(101,-99,n,100,1000,"x",large)),"bounded archive insert");
            String previousIssue = LocalData.lastIssue;
            int warnings = Logger.warnings.get(), errors = Logger.errors.get();
            LocalData.lastIssue = null;
            try {
                for (int id = 16; id <= 17; id++) {
                    try {
                        full.save(new LocalStateStore.Record(101, -99, id, 100, 1000, "x", large));
                        throw new AssertionError("archive exceeded byte budget");
                    } catch (LocalStateStore.ArchiveCapacityException capacity) {
                        LocalData.issue(capacity);
                    }
                }
                check("ArchiveAtCapacity".equals(LocalData.lastIssue), "archive capacity status missing");
                check(Logger.warnings.get() == warnings + 1 && Logger.errors.get() == errors,
                        "repeated archive capacity logged as exceptions");
            } finally {
                LocalData.lastIssue = previousIssue;
            }
            check(full.records(101).size()==15,"full archive silently evicted data");
            check(!full.isAtCapacity(),"one large copy blocked smaller captures");
            LocalStateStore.Usage usage=full.usage(101);
            check(usage.accountEntries==15&&usage.totalEntries==15,"archive usage count wrong");
            check(full.topDialogs(101,5).size()==1&&full.topDialogs(101,5).get(0).dialog==-99,"topDialogs missing");
            check(LocalData.isEncryptedDialog(0x4000000000000001L)&&LocalData.isEncryptedDialog(1L<<32)
                    &&!LocalData.isEncryptedDialog(-100L)&&!LocalData.isEncryptedDialog(123L),"secret dialog mask wrong");
            rejects(()->full.save(new LocalStateStore.Record(101,-99,17,100,1000,"x",new byte[LocalStateStore.MAX_PAYLOAD+1])),"oversized payload accepted");
            MessagesStorage host=new MessagesStorage(new android.os.Handler(thread.getLooper()));host.accountId=909;
            NativeByteBuffer data=new NativeByteBuffer();data.previous=new TLRPC.MessageData(55,-77,0,"capture fixture");
            ConfigManager.durableDeletedMessages.setEnable(true);ConfigManager.showDeletedMessages.setEnable(true);
            LocalData.capture(host,-77,55,data);CountDownLatch done=new CountDownLatch(1);MessageStorage.post(done::countDown);
            check(done.await(10,TimeUnit.SECONDS),"capture worker stalled");
            check(LocalData.store().records(909).size()==1&&!data.reused,"production capture missing or stole native buffer");
            int remaining=(int)(LocalStateStore.MAX_BYTES-full.usage(101).totalBytes);
            check(full.save(new LocalStateStore.Record(101,-99,18,100,1000,"",new byte[remaining]))
                    &&full.isAtCapacity(),"true capacity did not stop captures");
            check(full.clearArchiveDialog(101,-99)==16&&!full.isAtCapacity(),"dialog cleanup failed");
            data.previous=new TLRPC.MessageData(56,-77,0,"ephemeral");data.previous.ttl=10;
            LocalData.capture(host,-77,56,data);done=new CountDownLatch(1);CountDownLatch barrier=done;MessageStorage.post(barrier::countDown);check(done.await(10,TimeUnit.SECONDS),"ttl worker stalled");
            check(LocalData.store().records(909).size()==1,"ephemeral message archived");
            data.previous=new TLRPC.MessageData(57,-77,0,"ordinary auto-delete");data.previous.ttl_period=60;
            LocalData.capture(host,-77,57,data);CountDownLatch expiryDone=new CountDownLatch(1);MessageStorage.post(expiryDone::countDown);
            check(expiryDone.await(10,TimeUnit.SECONDS)&&LocalData.store().records(909).size()==1,"ordinary expiring message archived");
        }finally{
            ConfigManager.durableDeletedMessages.setEnable(archived);
            ConfigManager.showDeletedMessages.setEnable(retained);
            thread.quitSafely();
            for(long account:new long[]{101,909}){
                full.revokeAccount(account);
                full.finishAccountCleanup(account);
            }
        }
        return checks;
    }
}
