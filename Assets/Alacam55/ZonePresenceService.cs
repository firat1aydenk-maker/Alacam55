using System;
using UnityEngine;

namespace Alacam55
{
    public sealed class ZonePresenceService : MonoBehaviour
    {
        public string CurrentZoneId { get; private set; } = AlacamZones.ZoneMeydan;
        public event Action<string> ZoneChanged;

        private void OnTriggerEnter(Collider other)
        {
            if (other == null)
                return;

            string zoneId = other.gameObject.name;
            if (zoneId == AlacamZones.ZoneMeydan || zoneId == AlacamZones.ZoneSahil ||
                zoneId == AlacamZones.ZoneBafra || zoneId == AlacamZones.ZoneBati)
            {
                SetZone(zoneId);
            }
        }

        public void SetZone(string zoneId)
        {
            if (string.IsNullOrWhiteSpace(zoneId) || zoneId == CurrentZoneId)
                return;

            CurrentZoneId = zoneId;
            ZoneChanged?.Invoke(CurrentZoneId);
        }
    }
}
