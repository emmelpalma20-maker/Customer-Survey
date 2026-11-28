/**
 * Customer Survey — Google Apps Script Web App Backend (Code.gs)
 *
 * Deployment Instructions:
 * 1. Open the branch Google Sheet -> Extensions -> Apps Script.
 * 2. Paste this entire file into Code.gs and click Save.
 * 3. Click Deploy -> New deployment -> Web app:
 *      - Execute as: Me
 *      - Who has access: Anyone
 * 4. Copy the Web App URL (ending in /exec) into the Android app's Settings if updating.
 *
 * Behavior:
 * - Looks up the worksheet tab named after `transactionDate` (e.g., "12-01-2026").
 * - If that tab does NOT exist, automatically duplicates the template tab (`sheets[1]`, the
 *   second tab, preserving all merged cells, column structures, and formulas) and renames it.
 * - Maps MORNING (Cols A-D), MID (Cols F-I), and NIGHT (Cols K-N) fields into exact cell coordinates.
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
    pumasok: "A10",            // Merged A10:A30
    bumili: "B10",             // Merged B10:B30
    hindiBumili: "C10",        // Merged C10:C30
    outOfStockQty: "D12",      // Merged D12:D15
    priceIssuesQty: "D17",     // Merged D17:D20
    noMoneyQty: "D22",         // Merged D22:D25
    canvassQty: "D27",         // Merged D27:D30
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
    pumasok: "F10",            // Merged F10:F30
    bumili: "G10",             // Merged G10:G30
    hindiBumili: "H10",        // Merged H10:H30
    outOfStockQty: "I12",      // Merged I12:I15
    priceIssuesQty: "I17",     // Merged I17:I20
    noMoneyQty: "I22",         // Merged I22:I25
    canvassQty: "I27",         // Merged I27:I30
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
    pumasok: "K10",            // Merged K10:K30
    bumili: "L10",             // Merged L10:L30
    hindiBumili: "M10",        // Merged M10:M30
    outOfStockQty: "N12",      // Merged N12:N15
    priceIssuesQty: "N17",     // Merged N17:N20
    noMoneyQty: "N22",         // Merged N22:N25
    canvassQty: "N27",         // Merged N27:N30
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
      return jsonResponse("error", "Missing required field: transactionDate (MM-dd-yyyy).");
    }

    var mapping = SHIFT_CELL_MAP[shiftKey];
    if (!mapping) {
      return jsonResponse("error", "Invalid shift '" + shiftKey + "'. Expected MORNING, MID, or NIGHT.");
    }

    var ss = SpreadsheetApp.getActiveSpreadsheet();
    var sheet = ss.getSheetByName(dateTabName);
    var createdNewTab = false;

    if (!sheet) {
      var sheets = ss.getSheets();
      // Duplicate the second tab (sheets[1]) as the template, falling back to sheets[0] if only 1 tab exists.
      var templateSheet = sheets.length > 1 ? sheets[1] : sheets[0];
      sheet = templateSheet.copyTo(ss);
      sheet.setName(dateTabName);
      clearAllShiftDataCells(sheet);
      createdNewTab = true;
    }

    // 1st Section: Header & Duty Details
    sheet.getRange(mapping.branchOutlet).setValue(payload.branchOutlet || "");
    sheet.getRange(mapping.transactionDate).setValue(dateTabName);
    sheet.getRange(mapping.openingTime).setValue(payload.openingTime || "");
    sheet.getRange(mapping.shift).setValue(shiftKey);
    sheet.getRange(mapping.salesStaffOnDuty).setValue(payload.salesStaffOnDuty || "");
    sheet.getRange(mapping.closingTime).setValue(payload.closingTime || "");

    // 1st Section: Customer Foot Traffic Tally (top-left of merged cells)
    sheet.getRange(mapping.pumasok).setValue(toNumber(payload.pumasok));
    sheet.getRange(mapping.bumili).setValue(toNumber(payload.bumili));
    sheet.getRange(mapping.hindiBumili).setValue(toNumber(payload.hindiBumili));

    // 2nd Section: Reasons for Not Buying Totals (top-left of merged cells)
    sheet.getRange(mapping.outOfStockQty).setValue(toNumber(payload.outOfStockQty));
    sheet.getRange(mapping.priceIssuesQty).setValue(toNumber(payload.priceIssuesQty));
    sheet.getRange(mapping.noMoneyQty).setValue(toNumber(payload.dontHaveEnoughMoneyQty));
    sheet.getRange(mapping.canvassQty).setValue(toNumber(payload.canvassQty));

    // 2nd Section: Itemized Reason Logs (Rows 33 to 52 — padded to 20 rows)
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
    try {
      lock.releaseLock();
    } catch (ignored) {}
  }
}

function doGet() {
  return jsonResponse("ok", "Customer Survey Google Apps Script endpoint is active.");
}

function clearAllShiftDataCells(sheet) {
  var shifts = ["MORNING", "MID", "NIGHT"];
  for (var i = 0; i < shifts.length; i++) {
    var m = SHIFT_CELL_MAP[shifts[i]];
    var singleCells = [
      m.branchOutlet, m.transactionDate, m.openingTime,
      m.shift, m.salesStaffOnDuty, m.closingTime,
      m.pumasok, m.bumili, m.hindiBumili,
      m.outOfStockQty, m.priceIssuesQty, m.noMoneyQty, m.canvassQty
    ];
    for (var j = 0; j < singleCells.length; j++) {
      sheet.getRange(singleCells[j]).clearContent();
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
    var text = i < list.length && list[i] != null ? String(list[i]).trim() : "";
    rows.push([text]);
  }
  return rows;
}

function jsonResponse(status, message, extra) {
  var body = {
    status: status,
    message: message
  };
  if (extra) {
    for (var key in extra) {
      if (Object.prototype.hasOwnProperty.call(extra, key)) {
        body[key] = extra[key];
      }
    }
  }
  return ContentService
    .createTextOutput(JSON.stringify(body))
    .setMimeType(ContentService.MimeType.JSON);
}
