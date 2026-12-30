using System;

namespace Alacam55
{
    public enum JobType
    {
        PideDelivery,
        MarketParcel,
        PropertyCheck
    }

    public static class AlacamZones
    {
        public const string ZoneMeydan = "zone_meydan";
        public const string ZoneSahil = "zone_sahil";
        public const string ZoneBafra = "zone_bafra";
        public const string ZoneBati = "zone_bati";
    }

    [Serializable]
    public sealed class JobLedgerEntry
    {
        public string JobId;
        public long DeltaAmount;
        public string TxType;
        public string Description;

        public string FirestoreDocumentId => $"job_{JobId}";
    }
}
