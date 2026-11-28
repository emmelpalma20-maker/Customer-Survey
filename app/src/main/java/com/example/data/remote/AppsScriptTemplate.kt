package com.example.data.remote

object AppsScriptTemplate {
    val CODE_GS: String = """
/**
 * Customer Survey — Google Apps Script Web App Backend (Code.gs)
 * Deploy as Web App -> Execute as: Me -> Who has access: Anyone
 */

var MAX_ITEMIZED_ROWS = 20;

var SHIFT_CELL_MAP = {
  MORNING: {
    branchOutlet: "B3",
    transactionDate: "B4",
    openingTime: "B5",
    shift: "D3",
    salesStaffOnDuty: "D4",
    closingTime: "D5",
    pumasok: "A10",
    bumili: "B10",
    hindiBumili: "C10",
    outOfStockQty: "D12",
    priceIssuesQty: "D17",
    noMoneyQty: "D22",
    canvassQty: "D27",
    outOfStockRange: "A33:A52",
    priceIssuesRange: "B33:B52",
    noMoneyRange: "C33:C52",
    canvassRange: "D33:D52"
  },
  MID: {
    branchOutlet: "G3",
    transactionDate: "G4",
    openingTime: "G5",
    shift: "I3",
    salesStaffOnDuty: "I4",
    closingTime: "I5",
    pumasok: "F10",
    bumili: "G10",
    hindiBumili: "H10",
    outOfStockQty: "I12",
    priceIssuesQty: "I17",
    noMoneyQty: "I22",
    canvassQty: "I27",
    outOfStockRange: "F33:F52",
    priceIssuesRange: "G33:G52",
    noMoneyRange: "H33:H52",
    canvassRange: "I33:I52"
  },
  NIGHT: {
    branchOutlet: "L3",
    transactionDate: "L4",
    openingTime: "L5",
    shift: "N3",
    salesStaffOnDuty: "N4",
    closingTime: "N5",
    pumasok: "K10",
    bumili: "L10",
    hindiBumili: "M10",
    outOfStockQty: "N12",
    priceIssuesQty: "N17",
    noMoneyQty: "N22",
    canvassQty: "N27",
    outOfStockRange: "K33:K52",
    priceIssuesRange: "L33:L52",
    noMoneyRange: "M33:M52",
    canvassRange: "N33:N52"
  }
};

function doPost(e) {
  var lock = LockService.getScriptLock();
  try {
    lock.waitLock(15000);
    if (!e || !e.postData || !e.postData.contents) {
      return jsonResponse("error", "Empty POST request body.");
    }

    var payload = JSON.parse(e.postData.contents);
    var dateTabName = String(payload.transactionDate || "").trim();
    var shiftKey = String(payload.shift || "").trim().toUpperCase();

    if (!dateTabName) {
      return jsonResponse("error", "Missing transactionDate (MM-dd-yyyy).");
    }

    var mapping = SHIFT_CELL_MAP[shiftKey];
    if (!mapping) {
      return jsonResponse("error", "Invalid shift: " + shiftKey);
    }

    var ss = SpreadsheetApp.getActiveSpreadsheet();
    var sheet = ss.getSheetByName(dateTabName);
    var createdNewTab = false;

    if (!sheet) {
      var sheets = ss.getSheets();
      var templateSheet = sheets.length > 1 ? sheets[1] : sheets[0];
      sheet = templateSheet.copyTo(ss);
      sheet.setName(dateTabName);
      clearAllShiftDataCells(sheet);
      createdNewTab = true;
    }

    sheet.getRange(mapping.branchOutlet).setValue(payload.branchOutlet || "");
    sheet.getRange(mapping.transactionDate).setValue(dateTabName);
    sheet.getRange(mapping.openingTime).setValue(payload.openingTime || "");
    sheet.getRange(mapping.shift).setValue(shiftKey);
    sheet.getRange(mapping.salesStaffOnDuty).setValue(payload.salesStaffOnDuty || "");
    sheet.getRange(mapping.closingTime).setValue(payload.closingTime || "");

    sheet.getRange(mapping.pumasok).setValue(toNumber(payload.pumasok));
    sheet.getRange(mapping.bumili).setValue(toNumber(payload.bumili));
    sheet.getRange(mapping.hindiBumili).setValue(toNumber(payload.hindiBumili));

    sheet.getRange(mapping.outOfStockQty).setValue(toNumber(payload.outOfStockQty));
    sheet.getRange(mapping.priceIssuesQty).setValue(toNumber(payload.priceIssuesQty));
    sheet.getRange(mapping.noMoneyQty).setValue(toNumber(payload.dontHaveEnoughMoneyQty));
    sheet.getRange(mapping.canvassQty).setValue(toNumber(payload.canvassQty));

    sheet.getRange(mapping.outOfStockRange).setValues(toColumnMatrix(payload.outOfStockItems));
    sheet.getRange(mapping.priceIssuesRange).setValues(toColumnMatrix(payload.priceIssuesItems));
    sheet.getRange(mapping.noMoneyRange).setValues(toColumnMatrix(payload.dontHaveEnoughMoneyItems));
    sheet.getRange(mapping.canvassRange).setValues(toColumnMatrix(payload.canvassItems));

    SpreadsheetApp.flush();

    return jsonResponse("success", "Synced " + shiftKey + " shift to tab " + dateTabName, {
      sheetName: dateTabName,
      createdNewTab: createdNewTab,
      shift: shiftKey
    });
  } catch (err) {
    return jsonResponse("error", err && err.message ? err.message : String(err));
  } finally {
    try { lock.releaseLock(); } catch (ignored) {}
  }
}

function doGet() {
  return jsonResponse("ok", "Customer Survey Apps Script endpoint is active.");
}

function clearAllShiftDataCells(sheet) {
  var shifts = ["MORNING", "MID", "NIGHT"];
  for (var i = 0; i < shifts.length; i++) {
    var m = SHIFT_CELL_MAP[shifts[i]];
    var cells = [
      m.branchOutlet, m.transactionDate, m.openingTime,
      m.shift, m.salesStaffOnDuty, m.closingTime,
      m.pumasok, m.bumili, m.hindiBumili,
      m.outOfStockQty, m.priceIssuesQty, m.noMoneyQty, m.canvassQty
    ];
    for (var j = 0; j < cells.length; j++) {
      sheet.getRange(cells[j]).clearContent();
    }
    sheet.getRange(m.outOfStockRange).clearContent();
    sheet.getRange(m.priceIssuesRange).clearContent();
    sheet.getRange(m.noMoneyRange).clearContent();
    sheet.getRange(m.canvassRange).clearContent();
  }
}

function toNumber(val) {
  var n = Number(val);
  return isNaN(n) ? 0 : n;
}

function toColumnMatrix(items) {
  var list = Array.isArray(items) ? items : [];
  var rows = [];
  for (var i = 0; i < MAX_ITEMIZED_ROWS; i++) {
    rows.push([i < list.length && list[i] != null ? String(list[i]).trim() : ""]);
  }
  return rows;
}

function jsonResponse(status, message, extra) {
  var body = { status: status, message: message };
  if (extra) {
    for (var k in extra) {
      if (Object.prototype.hasOwnProperty.call(extra, k)) body[k] = extra[k];
    }
  }
  return ContentService
    .createTextOutput(JSON.stringify(body))
    .setMimeType(ContentService.MimeType.JSON);
}
    """.trimIndent()
}
