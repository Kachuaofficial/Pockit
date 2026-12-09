"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const crypto=require("node:crypto");
const P=require("../monetization/policy");
const {validateEntries,createOfflineService}=require("../monetization/offline");
const emulator=!!process.env.FIRESTORE_EMULATOR_HOST;

test("offline sync validation rejects malformed and duplicate entries",()=>{
  const now=1795392000000;
  const row={id:crypto.randomUUID(),title:"Lunch",amountPaise:4900,type:"EXPENSE",category:"Food",createdAtMillis:now};
  assert.equal(validateEntries([row],now)[0].amountPaise,4900);
  for(const patch of [{amountPaise:-1},{amountPaise:1.1},{type:"CASH"},{title:""},{id:"../bad"},{createdAtMillis:now+P.DAY}])
    assert.throws(()=>validateEntries([{...row,...patch}],now),{code:"invalid-argument"});
  assert.throws(()=>validateEntries([row,row],now),{code:"invalid-argument"});
  assert.throws(()=>validateEntries([],now),{code:"invalid-argument"});
});

test("offline sync is free, account-scoped and idempotent",{skip:!emulator},async()=>{
  const {initializeApp,deleteApp}=require("firebase-admin/app"),{getFirestore}=require("firebase-admin/firestore");
  const app=initializeApp({projectId:"demo-pockit-commerce"},"offline-"+crypto.randomUUID()),db=getFirestore(app);
  const now=1795392000000,uid="offline_"+crypto.randomUUID(),offline=createOfflineService(db,()=>now);
  const row={id:crypto.randomUUID(),title:"Offline lunch",amountPaise:4900,type:"EXPENSE",category:"Food",createdAtMillis:now};
  const data={requestId:crypto.randomUUID(),entries:[row]};
  try {
    const results=await Promise.all([offline.sync(uid,data),offline.sync(uid,data),offline.sync(uid,data)]);
    assert.ok(results.every(x=>x.balancePaise===-4900));
    assert.equal((await db.collection("users").doc(uid).collection("transactions").get()).size,1);
    await assert.rejects(offline.sync(uid,{...data,entries:[{...row,amountPaise:5000}]}),{code:"already-exists"});
    const next={requestId:crypto.randomUUID(),entries:[{...row,id:crypto.randomUUID(),type:"INCOME",amountPaise:10000}]};
    assert.equal((await offline.sync(uid,next)).balancePaise,5100);
  } finally {await deleteApp(app)}
});

test("offline sync validation keeps old fingerprints and checks account ids",()=>{
  const now=1795392000000;
  const row={id:crypto.randomUUID(),title:"Lunch",amountPaise:4900,type:"EXPENSE",category:"Food",createdAtMillis:now};
  assert.equal("accountId" in validateEntries([row],now)[0],false);
  assert.equal("accountId" in validateEntries([{...row,accountId:null}],now)[0],false);
  const id=crypto.randomUUID();
  assert.equal(validateEntries([{...row,accountId:id}],now)[0].accountId,id);
  assert.throws(()=>validateEntries([{...row,accountId:"../x"}],now),{code:"invalid-argument"});
});

test("offline sync moves tracked accounts and leaves the rest Not assigned",{skip:!emulator},async()=>{
  const {initializeApp,deleteApp}=require("firebase-admin/app"),{getFirestore}=require("firebase-admin/firestore");
  const app=initializeApp({projectId:"demo-pockit-commerce"},"offline-acct-"+crypto.randomUUID()),db=getFirestore(app);
  const now=1795392000000,uid="offline_"+crypto.randomUUID(),offline=createOfflineService(db,()=>now);
  const user=db.collection("users").doc(uid),bank=crypto.randomUUID(),old=crypto.randomUUID(),gone=crypto.randomUUID();
  try {
    await user.collection("wallets").doc("main").set({balancePaise:50000,assignedPaise:30000});
    await user.collection("accounts").doc(bank).set({name:"ICICI",type:"BANK",balancePaise:30000,tracked:true,archived:false});
    await user.collection("accounts").doc(old).set({name:"Old",type:"BANK",balancePaise:0,tracked:true,archived:true});
    const rows=[
      {id:crypto.randomUUID(),title:"Lunch",amountPaise:5000,type:"EXPENSE",category:"Food",createdAtMillis:now,accountId:bank},
      {id:crypto.randomUUID(),title:"Gift",amountPaise:2000,type:"INCOME",category:"Income",createdAtMillis:now,accountId:old},
      {id:crypto.randomUUID(),title:"Tea",amountPaise:1000,type:"EXPENSE",category:"Food",createdAtMillis:now,accountId:gone},
      {id:crypto.randomUUID(),title:"Bus",amountPaise:500,type:"EXPENSE",category:"Travel",createdAtMillis:now}];
    const data={requestId:crypto.randomUUID(),entries:rows};
    const results=await Promise.all([offline.sync(uid,data),offline.sync(uid,data)]);
    assert.ok(results.every(x=>x.balancePaise===45500));
    const main=(await user.collection("wallets").doc("main").get()).data();
    assert.equal(main.assignedPaise,25000);
    assert.equal((await user.collection("accounts").doc(bank).get()).get("balancePaise"),25000);
    assert.equal((await user.collection("accounts").doc(old).get()).get("balancePaise"),0);
    assert.equal((await user.collection("transactions").doc(rows[0].id).get()).get("accountId"),bank);
    assert.equal((await user.collection("transactions").doc(rows[2].id).get()).get("accountId"),undefined);
  } finally {await deleteApp(app)}
});
