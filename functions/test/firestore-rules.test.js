"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const crypto=require("node:crypto");
const emulator=!!process.env.FIRESTORE_EMULATOR_HOST;

test("Firestore rules scope profiles, shared expenses and settlement transitions",{skip:!emulator},async()=>{
  const {initializeTestEnvironment,assertSucceeds,assertFails}=require("@firebase/rules-unit-testing");
  const {doc,getDoc,setDoc,updateDoc,deleteDoc}=require("firebase/firestore");
  const env=await initializeTestEnvironment({projectId:"demo-pockit-commerce"});
  const suffix=crypto.randomUUID(),alice="alice_"+suffix,bob="bob_"+suffix,outsider="outsider_"+suffix;
  const space="space_"+suffix,settlement="settlement_"+suffix,friendTx="friendtx_"+suffix;
  try {
    await env.withSecurityRulesDisabled(async ctx=>{
      const db=ctx.firestore();
      await setDoc(doc(db,"users",alice),{email:"private@example.test",fcmToken:"private-token"});
      await setDoc(doc(db,"publicProfiles",alice),{uid:alice,name:"Alice",photoUrl:"https://example.test/a.jpg"});
      await setDoc(doc(db,"spaces",space),{createdBy:alice,memberIds:[alice,bob],members:[{id:alice,name:"Alice"},{id:bob,name:"Bob"}],inviteCode:"ABCDEF",name:"Trip"});
      await setDoc(doc(db,"spaces",space,"expenses",settlement),{id:settlement,title:"Settled up",amountPaise:1000,sharesPaise:{[bob]:1000},shares:{[bob]:10},paidById:alice,isSettlement:true,isConfirmed:false});
      await setDoc(doc(db,"friendships",`${alice}_${bob}`),{id:`${alice}_${bob}`,users:[alice,bob],userNames:{[alice]:"Alice",[bob]:"Bob"}});
    });
    const a=env.authenticatedContext(alice).firestore(),b=env.authenticatedContext(bob).firestore(),x=env.authenticatedContext(outsider).firestore();
    await assertSucceeds(getDoc(doc(a,"users",alice)));
    await assertFails(getDoc(doc(b,"users",alice)));
    await assertSucceeds(getDoc(doc(b,"publicProfiles",alice)));
    await assertFails(updateDoc(doc(b,"publicProfiles",alice),{name:"Mallory"}));
    await assertSucceeds(getDoc(doc(b,"spaces",space,"expenses",settlement)));
    await assertFails(getDoc(doc(x,"spaces",space,"expenses",settlement)));
    await assertSucceeds(updateDoc(doc(b,"spaces",space,"expenses",settlement),{isConfirmed:true}));
    await assertFails(deleteDoc(doc(a,"spaces",space,"expenses",settlement)));
    await env.withSecurityRulesDisabled(async ctx=>{
      await setDoc(doc(ctx.firestore(),"spaces",space,"expenses",settlement),{id:settlement,title:"Settled up",amountPaise:1000,sharesPaise:{[bob]:1000},shares:{[bob]:10},paidById:alice,isSettlement:true,isConfirmed:false});
    });
    await assertSucceeds(deleteDoc(doc(a,"spaces",space,"expenses",settlement)));
    await assertFails(updateDoc(doc(x,"spaces",space),{memberIds:[alice,bob,outsider]}));
    await assertSucceeds(setDoc(doc(a,"friend_transactions",friendTx),{id:friendTx,creatorId:alice,creatorName:"Alice",friendId:bob,participantIds:[alice,bob],amountPaise:1000,direction:"GAVE_UDHAR",description:"Lunch",status:"PENDING",timestamp:1}));
    await assertSucceeds(getDoc(doc(b,"friend_transactions",friendTx)));
    await assertFails(getDoc(doc(x,"friend_transactions",friendTx)));
    await assertSucceeds(updateDoc(doc(b,"friend_transactions",friendTx),{status:"CONFIRMED"}));
    await assertFails(updateDoc(doc(a,"friend_transactions",friendTx),{status:"REJECTED"}));
  } finally { await env.cleanup(); }
});
