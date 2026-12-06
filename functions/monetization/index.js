"use strict";
const {onCall,HttpsError}=require("firebase-functions/v2/https");
const logger=require("firebase-functions/logger");
const {getFirestore}=require("firebase-admin/firestore");
const P=require("./policy");
const db=getFirestore();
const OFFLINE_SYNC_FAILURE="Cloud sync is temporarily unavailable. Your entries are safe and will retry.";
function callable(handler,consume=false,name="Offline sync",failureMessage=OFFLINE_SYNC_FAILURE) {
  return onCall({region:"asia-south2",enforceAppCheck:true,consumeAppCheckToken:consume,maxInstances:20,timeoutSeconds:60},async request=>{
    try { return await handler(P.requireUser(request),request.data||{}); }
    catch(error) {
      if(error instanceof P.CommerceError) throw new HttpsError(error.code,error.message);
      // Google API errors carry the HTTP status and reason (e.g. 401/403 when the service account lacks Play Console access).
      logger.error(`${name} failed`,{
        code:error.code||error.response?.status||"unknown",
        reason:error.response?.data?.error?.message||error.message||"unknown"
      });
      throw new HttpsError("unavailable",failureMessage);
    }
  });
}
const offline = require("./offline").createOfflineService(db);
exports.syncOfflineTransactions=callable((uid,data)=>offline.sync(uid,data),true);

const { createPlaySubscriptionService } = require("./play-subscription");
const playSubscriptions = createPlaySubscriptionService(db);
exports.syncPlayProSubscription = callable((uid,data)=>playSubscriptions.sync(uid,data),true,
  "Pro subscription verification","Pockit couldn't confirm your subscription with Google Play right now. Please try again.");
