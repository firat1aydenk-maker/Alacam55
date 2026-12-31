using System;
using System.Collections.Generic;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using UnityEngine;

#if FIREBASE_UNITY_SDK
using Firebase.Auth;
using Firebase.Firestore;
#endif

namespace Alacam55
{
    public sealed class FirebaseEconomyBridge : MonoBehaviour
    {
        private static readonly Regex ValidDocumentId = new Regex("^[a-zA-Z0-9_-]{1,120}$", RegexOptions.Compiled);

        public async Task<bool> WriteJobLedgerEntryAsync(JobLedgerEntry entry)
        {
            bool validType = entry != null && (entry.TxType == "JOB_REWARD" || entry.TxType == "JOB_PENALTY");
            bool validDescription = entry != null && !string.IsNullOrWhiteSpace(entry.Description) && entry.Description.Length <= 80;
            bool validAmount = entry != null && entry.DeltaAmount >= -500000 && entry.DeltaAmount <= 500000;
            if (entry == null || string.IsNullOrWhiteSpace(entry.JobId) || !ValidDocumentId.IsMatch(entry.JobId) ||
                !validType || !validDescription || !validAmount)
            {
                Debug.LogError("Job ledger entries require a valid ID, JOB_REWARD/JOB_PENALTY type, a description of 1-80 characters, and an amount within the Firestore rule limits.");
                return false;
            }

#if FIREBASE_UNITY_SDK
            FirebaseUser user = FirebaseAuth.DefaultInstance.CurrentUser;
            if (user == null)
            {
                Debug.LogError("Cannot write the economy ledger without an authenticated Firebase user.");
                return false;
            }

            string documentId = $"job_{entry.JobId}";
            var data = new Dictionary<string, object>
            {
                ["userId"] = user.UserId,
                ["deltaAmount"] = entry.DeltaAmount,
                ["txType"] = entry.TxType ?? string.Empty,
                ["description"] = entry.Description ?? string.Empty,
                ["createdAt"] = FieldValue.ServerTimestamp
            };

            try
            {
                await FirebaseFirestore.DefaultInstance
                    .Collection("users").Document(user.UserId)
                    .Collection("ledger").Document(documentId)
                    .SetAsync(data);
                return true;
            }
            catch (Exception exception)
            {
                Debug.LogError($"Firestore ledger write failed for {documentId}: {exception}");
                return false;
            }
#else
            Debug.LogError("Firebase Unity SDK is not installed. Add Firebase Auth and Firestore SDKs and define FIREBASE_UNITY_SDK.");
            await Task.CompletedTask;
            return false;
#endif
        }
    }
}
