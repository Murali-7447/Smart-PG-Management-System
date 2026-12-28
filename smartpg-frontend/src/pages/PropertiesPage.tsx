import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  BedDouble,
  Building2,
  MapPin,
  Plus,
  Snowflake,
} from 'lucide-react';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { Modal } from '../components/ui/Modal';
import { StatusBadge } from '../components/ui/StatusBadge';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { extractApiErrorMessage } from '../lib/errorHandler';
import { formatCurrency, formatEnumLabel } from '../lib/formatters';
import { propertyService } from '../services/propertyService';
import type {
  BedResponse,
  BedStatus,
  GenderType,
  PropertyResponse,
  RoomResponse,
  SharingType,
} from '../types/api';

type UpdatableBedStatus = Extract<
  BedStatus,
  'AVAILABLE' | 'RESERVED' | 'MAINTENANCE'
>;

const BED_PILL_STYLES: Record<BedStatus, string> = {
  AVAILABLE:
    'border-emerald-300 bg-emerald-50 text-emerald-800 hover:bg-emerald-100',
  OCCUPIED: 'border-rose-300 bg-rose-50 text-rose-800 cursor-not-allowed',
  RESERVED: 'border-amber-300 bg-amber-50 text-amber-800 hover:bg-amber-100',
  MAINTENANCE:
    'border-slate-300 bg-slate-100 text-slate-700 hover:bg-slate-200',
};

const NEXT_STATUS_CYCLE: Record<UpdatableBedStatus, UpdatableBedStatus> = {
  AVAILABLE: 'RESERVED',
  RESERVED: 'MAINTENANCE',
  MAINTENANCE: 'AVAILABLE',
};

export function PropertiesPage() {
  const { isAdmin } = useAuth();
  const { showSuccess, showError } = useToast();

  const [properties, setProperties] = useState<PropertyResponse[]>([]);
  const [selectedPropertyId, setSelectedPropertyId] = useState<number | null>(
    null
  );
  const [rooms, setRooms] = useState<RoomResponse[]>([]);
  const [isLoadingProperties, setIsLoadingProperties] = useState(true);
  const [isLoadingRooms, setIsLoadingRooms] = useState(false);

  const [isPropertyModalOpen, setIsPropertyModalOpen] = useState(false);
  const [isRoomModalOpen, setIsRoomModalOpen] = useState(false);
  const [updatingBedId, setUpdatingBedId] = useState<number | null>(null);

  // Property form state
  const [propName, setPropName] = useState('');
  const [propAddress, setPropAddress] = useState('');
  const [propCity, setPropCity] = useState('');
  const [propGender, setPropGender] = useState<GenderType>('BOYS');
  const [propAmenities, setPropAmenities] = useState('WiFi, Laundry, Power Backup');
  const [isSavingProperty, setIsSavingProperty] = useState(false);

  // Room form state
  const [roomNumber, setRoomNumber] = useState('');
  const [floorNumber, setFloorNumber] = useState(1);
  const [sharingType, setSharingType] = useState<SharingType>('DOUBLE');
  const [monthlyRentPerBed, setMonthlyRentPerBed] = useState(8500);
  const [securityDeposit, setSecurityDeposit] = useState(10000);
  const [acAvailable, setAcAvailable] = useState(true);
  const [isSavingRoom, setIsSavingRoom] = useState(false);

  const fetchProperties = useCallback(async () => {
    setIsLoadingProperties(true);
    try {
      const list = await propertyService.getProperties();
      setProperties(list);
      if (list.length > 0) {
        setSelectedPropertyId((prev) =>
          prev && list.some((p) => p.id === prev) ? prev : list[0].id
        );
      }
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to load properties.'));
    } finally {
      setIsLoadingProperties(false);
    }
  }, [showError]);

  const fetchRooms = useCallback(
    async (propertyId: number) => {
      setIsLoadingRooms(true);
      try {
        const roomList = await propertyService.getPropertyRooms(propertyId);
        setRooms(roomList);
      } catch (error) {
        showError(extractApiErrorMessage(error, 'Failed to load rooms.'));
      } finally {
        setIsLoadingRooms(false);
      }
    },
    [showError]
  );

  useEffect(() => {
    fetchProperties();
  }, [fetchProperties]);

  useEffect(() => {
    if (selectedPropertyId !== null) {
      fetchRooms(selectedPropertyId);
    } else {
      setRooms([]);
    }
  }, [selectedPropertyId, fetchRooms]);

  const handleCreateProperty = async (event: FormEvent) => {
    event.preventDefault();
    setIsSavingProperty(true);
    try {
      const created = await propertyService.createProperty({
        name: propName.trim(),
        address: propAddress.trim(),
        city: propCity.trim(),
        genderType: propGender,
        amenities: propAmenities.trim(),
      });
      showSuccess(`Property "${created.name}" created.`);
      setIsPropertyModalOpen(false);
      setPropName('');
      setPropAddress('');
      setPropCity('');
      await fetchProperties();
      setSelectedPropertyId(created.id);
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to create property.'));
    } finally {
      setIsSavingProperty(false);
    }
  };

  const handleCreateRoom = async (event: FormEvent) => {
    event.preventDefault();
    if (selectedPropertyId === null) return;

    setIsSavingRoom(true);
    try {
      const created = await propertyService.createRoom(selectedPropertyId, {
        roomNumber: roomNumber.trim(),
        floorNumber: Number(floorNumber),
        sharingType,
        monthlyRentPerBed: Number(monthlyRentPerBed),
        securityDeposit: Number(securityDeposit),
        acAvailable,
      });
      showSuccess(`Room ${created.roomNumber} added with ${created.totalBeds} beds.`);
      setIsRoomModalOpen(false);
      setRoomNumber('');
      await Promise.all([fetchRooms(selectedPropertyId), fetchProperties()]);
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to create room.'));
    } finally {
      setIsSavingRoom(false);
    }
  };

  const handleCycleBedStatus = async (bed: BedResponse) => {
    if (bed.status === 'OCCUPIED') {
      showError('Occupied beds must be vacated from the Tenants & Allocations page.');
      return;
    }

    const nextStatus = NEXT_STATUS_CYCLE[bed.status as UpdatableBedStatus];
    setUpdatingBedId(bed.id);
    try {
      await propertyService.updateBedStatus(bed.id, nextStatus);
      showSuccess(`Bed ${bed.bedCode} updated to ${formatEnumLabel(nextStatus)}.`);
      if (selectedPropertyId !== null) {
        await Promise.all([fetchRooms(selectedPropertyId), fetchProperties()]);
      }
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to update bed status.'));
    } finally {
      setUpdatingBedId(null);
    }
  };

  const selectedProperty =
    properties.find((p) => p.id === selectedPropertyId) ?? null;

  if (isLoadingProperties) {
    return <LoadingSpinner label="Loading properties and beds..." />;
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Properties & Bed Grid
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Click any non-occupied bed pill to cycle status (Available → Reserved → Maintenance)
          </p>
        </div>

        <div className="flex items-center gap-3">
          {selectedProperty && (
            <button
              type="button"
              onClick={() => setIsRoomModalOpen(true)}
              className="inline-flex items-center gap-2 rounded-lg border border-indigo-200 bg-indigo-50 px-4 py-2 text-sm font-semibold text-indigo-700 hover:bg-indigo-100"
            >
              <Plus className="h-4 w-4" />
              Add Room
            </button>
          )}
          {isAdmin && (
            <button
              type="button"
              onClick={() => setIsPropertyModalOpen(true)}
              className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700"
            >
              <Plus className="h-4 w-4" />
              Add Property
            </button>
          )}
        </div>
      </div>

      {properties.length === 0 ? (
        <div className="rounded-xl border border-dashed border-slate-300 bg-white p-12 text-center">
          <Building2 className="mx-auto h-10 w-10 text-slate-400" />
          <p className="mt-3 text-base font-semibold text-slate-900">
            No properties found
          </p>
          <p className="mt-1 text-sm text-slate-500">
            Create your first PG property to start adding rooms and beds.
          </p>
        </div>
      ) : (
        <>
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3">
            {properties.map((property) => {
              const isSelected = property.id === selectedPropertyId;
              return (
                <button
                  key={property.id}
                  type="button"
                  onClick={() => setSelectedPropertyId(property.id)}
                  className={`rounded-xl border p-5 text-left transition-all ${
                    isSelected
                      ? 'border-indigo-600 bg-white ring-2 ring-indigo-600/15 shadow-sm'
                      : 'border-slate-200 bg-white hover:border-slate-300'
                  }`}
                >
                  <div className="flex items-start justify-between gap-2">
                    <h2 className="text-base font-bold text-slate-900">
                      {property.name}
                    </h2>
                    <StatusBadge status={property.active ? 'ACTIVE' : 'CLOSED'} />
                  </div>
                  <p className="mt-1 flex items-center gap-1 text-xs text-slate-500">
                    <MapPin className="h-3.5 w-3.5 shrink-0" />
                    {property.address}, {property.city}
                  </p>
                  <div className="mt-4 flex items-center justify-between border-t border-slate-100 pt-3 text-xs">
                    <span className="font-medium text-slate-600">
                      {property.genderType} • {property.totalRooms} rooms
                    </span>
                    <span className="font-semibold text-emerald-700">
                      {property.availableBeds}/{property.totalBeds} available
                    </span>
                  </div>
                </button>
              );
            })}
          </div>

          {selectedProperty && (
            <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
              <div className="mb-5 flex flex-wrap items-center justify-between gap-4 border-b border-slate-100 pb-4">
                <div>
                  <h2 className="text-lg font-bold text-slate-900">
                    {selectedProperty.name} — Rooms & Bed Occupancy
                  </h2>
                  <p className="text-xs text-slate-500">
                    Amenities: {selectedProperty.amenities || 'Standard'}
                  </p>
                </div>

                <div className="flex flex-wrap items-center gap-3 text-xs font-medium">
                  <span className="inline-flex items-center gap-1.5">
                    <span className="h-2.5 w-2.5 rounded-full bg-emerald-500" />
                    Available
                  </span>
                  <span className="inline-flex items-center gap-1.5">
                    <span className="h-2.5 w-2.5 rounded-full bg-rose-500" />
                    Occupied
                  </span>
                  <span className="inline-flex items-center gap-1.5">
                    <span className="h-2.5 w-2.5 rounded-full bg-amber-500" />
                    Reserved
                  </span>
                  <span className="inline-flex items-center gap-1.5">
                    <span className="h-2.5 w-2.5 rounded-full bg-slate-400" />
                    Maintenance
                  </span>
                </div>
              </div>

              {isLoadingRooms ? (
                <LoadingSpinner label="Loading rooms..." />
              ) : rooms.length === 0 ? (
                <p className="py-10 text-center text-sm text-slate-500">
                  No rooms added to this property yet. Click &ldquo;Add Room&rdquo; to create one.
                </p>
              ) : (
                <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
                  {rooms.map((room) => (
                    <div
                      key={room.id}
                      className="rounded-xl border border-slate-200 bg-slate-50/70 p-4"
                    >
                      <div className="flex items-start justify-between gap-2">
                        <div>
                          <div className="flex items-center gap-2">
                            <h3 className="text-base font-bold text-slate-900">
                              Room {room.roomNumber}
                            </h3>
                            <span className="rounded bg-slate-200 px-2 py-0.5 text-[11px] font-semibold text-slate-700">
                              Floor {room.floorNumber}
                            </span>
                            {room.acAvailable && (
                              <span className="inline-flex items-center gap-1 rounded bg-sky-100 px-2 py-0.5 text-[11px] font-semibold text-sky-700">
                                <Snowflake className="h-3 w-3" />
                                AC
                              </span>
                            )}
                          </div>
                          <p className="mt-1 text-xs text-slate-500">
                            {formatEnumLabel(room.sharingType)} •{' '}
                            {formatCurrency(room.monthlyRentPerBed)}/bed • Deposit{' '}
                            {formatCurrency(room.securityDeposit)}
                          </p>
                        </div>
                        <span className="text-xs font-semibold text-slate-600">
                          {room.availableBeds}/{room.totalBeds} free
                        </span>
                      </div>

                      <div className="mt-4 flex flex-wrap gap-2">
                        {room.beds.map((bed) => (
                          <button
                            key={bed.id}
                            type="button"
                            disabled={updatingBedId === bed.id}
                            onClick={() => handleCycleBedStatus(bed)}
                            title={
                              bed.status === 'OCCUPIED'
                                ? 'Occupied by a tenant'
                                : 'Click to cycle bed status'
                            }
                            className={`inline-flex items-center gap-1.5 rounded-lg border px-3 py-1.5 text-xs font-semibold transition-colors ${
                              BED_PILL_STYLES[bed.status]
                            }`}
                          >
                            <BedDouble className="h-3.5 w-3.5" />
                            <span>{bed.bedCode}</span>
                            <span className="opacity-75">
                              ({formatEnumLabel(bed.status)})
                            </span>
                          </button>
                        ))}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </section>
          )}
        </>
      )}

      <Modal
        isOpen={isPropertyModalOpen}
        onClose={() => setIsPropertyModalOpen(false)}
        title="Add New Property"
        subtitle="Create a PG building to manage rooms and beds"
      >
        <form onSubmit={handleCreateProperty} className="space-y-4">
          <div>
            <label className="block text-sm font-medium text-slate-700">
              Property Name
            </label>
            <input
              type="text"
              required
              value={propName}
              onChange={(e) => setPropName(e.target.value)}
              placeholder="SmartPG Koramangala"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Address
            </label>
            <input
              type="text"
              required
              value={propAddress}
              onChange={(e) => setPropAddress(e.target.value)}
              placeholder="4th Block, Near Sony Signal"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-sm font-medium text-slate-700">
                City
              </label>
              <input
                type="text"
                required
                value={propCity}
                onChange={(e) => setPropCity(e.target.value)}
                placeholder="Bengaluru"
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>

            <div>
              <label className="block text-sm font-medium text-slate-700">
                Gender Type
              </label>
              <select
                value={propGender}
                onChange={(e) => setPropGender(e.target.value as GenderType)}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              >
                <option value="BOYS">Boys</option>
                <option value="GIRLS">Girls</option>
                <option value="CO_LIVING">Co-Living</option>
              </select>
            </div>
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Amenities
            </label>
            <input
              type="text"
              value={propAmenities}
              onChange={(e) => setPropAmenities(e.target.value)}
              placeholder="WiFi, Laundry, Gym, Meals"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div className="flex justify-end gap-3 pt-2">
            <button
              type="button"
              onClick={() => setIsPropertyModalOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSavingProperty}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
            >
              {isSavingProperty ? 'Creating...' : 'Create Property'}
            </button>
          </div>
        </form>
      </Modal>

      <Modal
        isOpen={isRoomModalOpen}
        onClose={() => setIsRoomModalOpen(false)}
        title="Add Room"
        subtitle={`Adding room to ${selectedProperty?.name ?? ''}`}
      >
        <form onSubmit={handleCreateRoom} className="space-y-4">
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Room Number
              </label>
              <input
                type="text"
                required
                value={roomNumber}
                onChange={(e) => setRoomNumber(e.target.value)}
                placeholder="101"
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>

            <div>
              <label className="block text-sm font-medium text-slate-700">
                Floor Number
              </label>
              <input
                type="number"
                required
                value={floorNumber}
                onChange={(e) => setFloorNumber(Number(e.target.value))}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Sharing Type
            </label>
            <select
              value={sharingType}
              onChange={(e) => setSharingType(e.target.value as SharingType)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            >
              <option value="SINGLE">Single (1 Bed)</option>
              <option value="DOUBLE">Double (2 Beds)</option>
              <option value="TRIPLE">Triple (3 Beds)</option>
              <option value="FOUR_SHARING">Four Sharing (4 Beds)</option>
            </select>
          </div>

          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Monthly Rent / Bed (₹)
              </label>
              <input
                type="number"
                required
                min={500}
                value={monthlyRentPerBed}
                onChange={(e) => setMonthlyRentPerBed(Number(e.target.value))}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>

            <div>
              <label className="block text-sm font-medium text-slate-700">
                Security Deposit (₹)
              </label>
              <input
                type="number"
                required
                min={0}
                value={securityDeposit}
                onChange={(e) => setSecurityDeposit(Number(e.target.value))}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
          </div>

          <label className="flex items-center gap-2 text-sm font-medium text-slate-700">
            <input
              type="checkbox"
              checked={acAvailable}
              onChange={(e) => setAcAvailable(e.target.checked)}
              className="h-4 w-4 rounded border-slate-300 text-indigo-600 focus:ring-indigo-500"
            />
            Air Conditioned (AC) Room
          </label>

          <div className="flex justify-end gap-3 pt-2">
            <button
              type="button"
              onClick={() => setIsRoomModalOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSavingRoom}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
            >
              {isSavingRoom ? 'Adding...' : 'Add Room'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
