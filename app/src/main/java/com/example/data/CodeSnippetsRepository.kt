package com.example.data

import com.example.model.CodeSnippet
import com.example.model.CodeSnippetTab

object CodeSnippetsRepository {

    val snippets: List<CodeSnippet> = listOf(
        CodeSnippet(
            tab = CodeSnippetTab.MANIFEST_JSON,
            title = "Dinamik Tabela Manifest & Delta Yanıtı",
            subtitle = "GET /api/v1/signs/manifest?chunk=c_12_08&since_version=142 (ETag destekli)",
            code = """
{
  "chunk_key": "c_12_08",
  "manifest_version": 148,
  "etag": "W/\"c_12_08-v148\"",
  "updated_at": "2026-12-30T10:15:00Z",
  "signs": [
    {
      "poi_id": "poi_alacam_014",
      "name_version": 4,
      "display_name": "Kardeş Makası Kuaför",
      "category": "service",
      "bg_hex": "#7F1D1D",
      "fg_hex": "#FDE047",
      "font_key": "tr_bold_condensed",
      "texture_atlas_url": null
    },
    {
      "poi_id": "poi_alacam_022",
      "name_version": 7,
      "display_name": "Karadeniz Kuru Fasulyeci",
      "category": "restaurant",
      "bg_hex": "#1E3A5F",
      "fg_hex": "#FB923C",
      "font_key": "tr_bold_condensed",
      "texture_atlas_url": "https://cdn.alacam55.app/signs/022_v7.astc"
    }
  ]
}
""".trimIndent()
        ),
        CodeSnippet(
            tab = CodeSnippetTab.POSTGRES_DDL,
            title = "PostgreSQL Şeması & Denetim İzi",
            subtitle = "Telif güvenli dinamik tabela + çift taraflı otoritatif ekonomi",
            code = """
CREATE TABLE pois (
  poi_id        TEXT PRIMARY KEY,
  osm_way_id    BIGINT,
  chunk_key     TEXT NOT NULL,
  pos_x         REAL NOT NULL,
  pos_y         REAL NOT NULL,
  pos_z         REAL NOT NULL,
  name_version  INT  NOT NULL DEFAULT 1,
  has_interior  BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE businesses (
  business_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  poi_id        TEXT NOT NULL UNIQUE REFERENCES pois(poi_id),
  display_name  VARCHAR(48) NOT NULL,
  name_version  INT NOT NULL DEFAULT 1,
  theme_bg_hex  CHAR(7) NOT NULL DEFAULT '#1E3A5F',
  theme_fg_hex  CHAR(7) NOT NULL DEFAULT '#F5C518',
  weekly_rent   BIGINT NOT NULL CHECK (weekly_rent >= 0),
  updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE business_name_history (
  history_id    BIGSERIAL PRIMARY KEY,
  poi_id        TEXT NOT NULL REFERENCES pois(poi_id),
  old_name      VARCHAR(48),
  new_name      VARCHAR(48) NOT NULL,
  new_version   INT NOT NULL,
  admin_id      UUID NOT NULL,
  reason        TEXT NOT NULL,
  changed_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Redis atomik mülk kilidi (Node/TS tarafı):
-- SET lock:prop:{poi_id} {token} NX PX 5000
-- + PostgreSQL transaction içinde SELECT ... FOR UPDATE
""".trimIndent()
        ),
        CodeSnippet(
            tab = CodeSnippetTab.UNITY_CS,
            title = "GC-Free Paket Okuyucu & ModalStack (Unity C#)",
            subtitle = "ArrayPool / Span<byte> ile 24B delta okuma ve Android Geri Tuşu",
            code = """
using System;
using System.Collections.Generic;
using UnityEngine;

public readonly struct TransformDelta
{
    public readonly uint EntityId;
    public readonly Vector3 Position;
    public readonly float YawDeg;
    public readonly Vector2 VelXZ;
    public readonly ushort StateFlags;
    public readonly uint ServerTick;

    public TransformDelta(ReadOnlySpan<byte> buf)
    {
        // Offsets 0..1: MsgType + Seq (önceden doğrulandı)
        EntityId   = BitConverter.ToUInt32(buf.Slice(2, 4));
        float x    = BitConverter.ToInt16(buf.Slice(6, 2)) * 0.1f;
        float y    = BitConverter.ToInt16(buf.Slice(8, 2)) * 0.1f;
        float z    = BitConverter.ToInt16(buf.Slice(10, 2)) * 0.1f;
        Position   = new Vector3(x, y, z);
        ushort rot = BitConverter.ToUInt16(buf.Slice(12, 2));
        YawDeg     = (rot & 0x0FFF) * (360f / 4096f);
        VelXZ      = new Vector2(
            BitConverter.ToInt16(buf.Slice(14, 2)) * 0.01f,
            BitConverter.ToInt16(buf.Slice(16, 2)) * 0.01f
        );
        StateFlags = BitConverter.ToUInt16(buf.Slice(18, 2));
        ServerTick = BitConverter.ToUInt32(buf.Slice(20, 4));
    }
}

public sealed class AndroidModalStack : MonoBehaviour
{
    private readonly Stack<Action> _closers = new(8);
    public void Push(Action onBack) => _closers.Push(onBack);
    public void Pop() { if (_closers.Count > 0) _closers.Pop(); }

    private void Update()
    {
        if (Input.GetKeyDown(KeyCode.Escape) && _closers.Count > 0)
            _closers.Pop().Invoke();
    }
}
""".trimIndent()
        ),
        CodeSnippet(
            tab = CodeSnippetTab.NODE_TS,
            title = "İzole Masa Odası Sözleşmesi (Node.js / TS)",
            subtitle = "Okey / 101 / Batak / Bilardo ortak oda arayüzü",
            code = """
export type TableGameType = 'OKEY' | 'OKEY_101' | 'BATAK' | 'BILLIARDS';

export interface TableRoomConfig {
  roomId: string;
  gameType: TableGameType;
  poiId: string;          // Hangi kıraathane / salon
  buyInMinor: bigint;     // Otoritatif masa girişi
  maxSeats: 2 | 4;
  tickRateHz: 1 | 2 | 20; // Bilardo: 20Hz, kart/taş: event
  reconnectTtlSec: number;
}

export interface RoomActionPayload {
  seq: number;
  idempotencyKey: string;
  action: 'DRAW' | 'DISCARD' | 'OPEN_MELD' | 'BID' | 'SHOT';
  data: Uint8Array;
}

export interface AuthoritativeRoomResult {
  roomId: string;
  winnerIds: string[];
  ledgerEntries: Array<{
    userId: string;
    deltaMinor: string;   // bigint -> JSON string
    reason: 'TABLE_WIN' | 'TABLE_FEE' | 'BUY_IN_REFUND';
  }>;
  replayHash: string;     // Şikayet & hile denetimi
}
""".trimIndent()
        )
    )
}
